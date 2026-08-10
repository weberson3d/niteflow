-- Place-linked city posts carry an explicit movement report and independently
-- verified proximity/visit status. Media from verified visits enters moderation
-- but never becomes visible automatically.

alter table public.gremlin_posts
    add column if not exists movement_level integer check (movement_level between 1 and 4),
    add column if not exists proximity_confirmed boolean not null default false,
    add column if not exists location_distance_m integer check (location_distance_m is null or location_distance_m >= 0);

create index if not exists gremlin_posts_place_recent_idx
    on public.gremlin_posts(place_id, created_at desc)
    where status = 'published' and place_id is not null;

create or replace function public.gremlin_register_verified_post_media()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    parent_post public.gremlin_posts%rowtype;
begin
    select * into parent_post
    from public.gremlin_posts
    where id = new.post_id;

    if parent_post.verified_visit
       and parent_post.place_id is not null
       and new.media_type = 'image' then
        insert into public.gremlin_place_media_assets (
            place_id, post_media_id, source, media_role,
            storage_bucket, storage_path, validation_state,
            validation_reason, represents_place, is_primary, updated_at
        ) values (
            parent_post.place_id, new.id, 'verified_visit', 'verified_visit',
            'gremlin-media', new.storage_path, 'needs_moderation',
            'verified_visit_media_requires_moderation', null, false, now()
        )
        on conflict (post_media_id) do nothing;
    end if;
    return new;
end;
$$;

drop trigger if exists gremlin_register_verified_post_media_trigger on public.gremlin_post_media;
create trigger gremlin_register_verified_post_media_trigger
after insert on public.gremlin_post_media
for each row execute function public.gremlin_register_verified_post_media();

revoke all on function public.gremlin_register_verified_post_media() from public, anon, authenticated;
