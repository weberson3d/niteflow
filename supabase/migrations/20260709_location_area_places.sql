-- Cache de áreas de 2 km e dados completos usados pelo app Niteflow.

create table if not exists public.area_cache (
    area_key text primary key,
    center_lat double precision not null,
    center_lng double precision not null,
    radius_m integer not null default 2000,
    status text not null default 'mapping'
        check (status in ('mapping', 'mapped', 'failed')),
    places_count integer not null default 0,
    claimed_at timestamptz not null default now(),
    mapped_at timestamptz,
    last_error text
);

alter table public.places add column if not exists formatted_address text;
alter table public.places add column if not exists short_formatted_address text;
alter table public.places add column if not exists national_phone_number text;
alter table public.places add column if not exists primary_type text;
alter table public.places add column if not exists primary_type_display_name text;
alter table public.places add column if not exists types jsonb not null default '[]'::jsonb;
alter table public.places add column if not exists google_maps_uri text;
alter table public.places add column if not exists website_uri text;
alter table public.places add column if not exists price_level text;
alter table public.places add column if not exists utc_offset_minutes integer;
alter table public.places add column if not exists regular_opening_hours jsonb;
alter table public.places add column if not exists current_opening_hours jsonb;
alter table public.places add column if not exists source_area_key text;
alter table public.places add column if not exists cover_photo_url text;
alter table public.places add column if not exists google_data_fetched_at timestamptz;

alter table public.place_photos add column if not exists photo_name text;
alter table public.place_photos add column if not exists author_attributions jsonb not null default '[]'::jsonb;
alter table public.place_photos add column if not exists google_maps_uri text;
alter table public.place_photos add column if not exists flag_content_uri text;
alter table public.place_photos add column if not exists storage_url text;
alter table public.place_photos add column if not exists sort_order integer not null default 0;

create unique index if not exists place_photos_photo_name_uidx
    on public.place_photos(photo_name) where photo_name is not null;
create unique index if not exists place_types_place_type_uidx
    on public.place_types(place_id, type);
create index if not exists places_source_area_key_idx
    on public.places(source_area_key);
create index if not exists places_location_idx
    on public.places(latitude, longitude);

grant select, insert, update on public.area_cache to anon, authenticated;
grant select, insert, update on public.places to anon, authenticated;
grant select, insert, update, delete on public.place_photos to anon, authenticated;
grant select, insert, update, delete on public.place_types to anon, authenticated;

create or replace function public.claim_area_mapping(
    p_area_key text,
    p_center_lat double precision,
    p_center_lng double precision,
    p_radius_m integer default 2000
) returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
    inserted_count integer;
    existing_status text;
    existing_claimed_at timestamptz;
begin
    insert into public.area_cache(area_key, center_lat, center_lng, radius_m, status)
    values (p_area_key, p_center_lat, p_center_lng, p_radius_m, 'mapping')
    on conflict (area_key) do nothing;

    get diagnostics inserted_count = row_count;
    if inserted_count = 1 then
        return true;
    end if;

    select status, claimed_at
      into existing_status, existing_claimed_at
      from public.area_cache
     where area_key = p_area_key;

    if existing_status = 'failed'
       or (existing_status = 'mapping' and existing_claimed_at < now() - interval '10 minutes') then
        update public.area_cache
           set status = 'mapping',
               center_lat = p_center_lat,
               center_lng = p_center_lng,
               radius_m = p_radius_m,
               claimed_at = now(),
               last_error = null
         where area_key = p_area_key;
        return true;
    end if;

    return false;
end;
$$;

create or replace function public.complete_area_mapping(
    p_area_key text,
    p_places_count integer
) returns void
language sql
security definer
set search_path = public
as $$
    update public.area_cache
       set status = 'mapped',
           places_count = greatest(p_places_count, 0),
           mapped_at = now(),
           last_error = null
     where area_key = p_area_key;
$$;

create or replace function public.fail_area_mapping(
    p_area_key text,
    p_error text
) returns void
language sql
security definer
set search_path = public
as $$
    update public.area_cache
       set status = 'failed',
           last_error = left(coalesce(p_error, 'unknown error'), 1000)
     where area_key = p_area_key;
$$;

grant execute on function public.claim_area_mapping(text, double precision, double precision, integer)
    to anon, authenticated;
grant execute on function public.complete_area_mapping(text, integer)
    to anon, authenticated;
grant execute on function public.fail_area_mapping(text, text)
    to anon, authenticated;

insert into storage.buckets(id, name, public, file_size_limit, allowed_mime_types)
values (
    'place-photos',
    'place-photos',
    true,
    10485760,
    array['image/jpeg', 'image/png', 'image/webp']
)
on conflict (id) do update
set public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "niteflow read place photos" on storage.objects;
create policy "niteflow read place photos"
on storage.objects for select
to public
using (bucket_id = 'place-photos');

drop policy if exists "niteflow insert place photos" on storage.objects;
create policy "niteflow insert place photos"
on storage.objects for insert
to anon, authenticated
with check (bucket_id = 'place-photos');

drop policy if exists "niteflow update place photos" on storage.objects;
create policy "niteflow update place photos"
on storage.objects for update
to anon, authenticated
using (bucket_id = 'place-photos')
with check (bucket_id = 'place-photos');

