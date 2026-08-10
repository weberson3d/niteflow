-- Shared backend jobs. The APK only records city demand in Supabase; provider
-- calls are executed by scheduled jobs and remain area/place scoped.

create extension if not exists pg_net with schema extensions;
create extension if not exists pg_cron with schema pg_catalog;

do $$
begin
    if not exists (select 1 from vault.secrets where name = 'GREMLIN_JOB_SECRET') then
        perform vault.create_secret(
            encode(extensions.gen_random_bytes(32), 'hex'),
            'GREMLIN_JOB_SECRET',
            'Internal authentication for scheduled Gremlin backend jobs'
        );
    end if;
end;
$$;

create table if not exists public.gremlin_city_demands (
    area_key text primary key,
    center_lat double precision not null check (center_lat between -85 and 85),
    center_lng double precision not null check (center_lng between -180 and 180),
    radius_m integer not null default 2000 check (radius_m between 500 and 50000),
    city_hint text,
    demand_count integer not null default 1 check (demand_count >= 1),
    last_demand_at timestamptz not null default now(),
    next_discovery_at timestamptz not null default now(),
    last_discovery_at timestamptz,
    status text not null default 'pending' check (status in ('pending', 'mapped', 'deferred', 'paused')),
    last_error text,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table public.gremlin_city_demands enable row level security;
revoke all on public.gremlin_city_demands from public, anon, authenticated;
grant select, insert, update on public.gremlin_city_demands to service_role;

create index if not exists gremlin_city_demands_due_idx
    on public.gremlin_city_demands(next_discovery_at, last_demand_at desc)
    where status <> 'paused';

create or replace function public.gremlin_register_city_demand(
    p_lat double precision,
    p_lng double precision,
    p_city_hint text default null
)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    earth constant double precision := 6378137;
    cell_size constant double precision := 2000;
    safe_lat double precision;
    cell_x bigint;
    cell_y bigint;
    center_x double precision;
    center_y double precision;
    result_key text;
    center_latitude double precision;
    center_longitude double precision;
begin
    if p_lat is null or p_lng is null or p_lat not between -85 and 85 or p_lng not between -180 and 180 then
        raise exception 'invalid_city_demand_location';
    end if;
    safe_lat := greatest(-85::double precision, least(85::double precision, p_lat));
    cell_x := floor((earth * radians(p_lng)) / cell_size);
    cell_y := floor((earth * ln(tan(pi() / 4 + radians(safe_lat) / 2))) / cell_size);
    center_x := (cell_x + 0.5) * cell_size;
    center_y := (cell_y + 0.5) * cell_size;
    center_latitude := degrees(2 * atan(exp(center_y / earth)) - pi() / 2);
    center_longitude := degrees(center_x / earth);
    result_key := 'g2_' || cell_x || '_' || cell_y;

    insert into public.gremlin_city_demands (
        area_key, center_lat, center_lng, city_hint, demand_count,
        last_demand_at, next_discovery_at, status
    ) values (
        result_key, center_latitude, center_longitude,
        nullif(left(trim(coalesce(p_city_hint, '')), 120), ''),
        1, now(), now(), 'pending'
    )
    on conflict (area_key) do update set
        center_lat = excluded.center_lat,
        center_lng = excluded.center_lng,
        city_hint = coalesce(excluded.city_hint, public.gremlin_city_demands.city_hint),
        demand_count = public.gremlin_city_demands.demand_count +
            case when public.gremlin_city_demands.last_demand_at < now() - interval '1 day' then 1 else 0 end,
        last_demand_at = now(),
        next_discovery_at = case
            when public.gremlin_city_demands.status = 'paused' then public.gremlin_city_demands.next_discovery_at
            when public.gremlin_city_demands.last_discovery_at is null then now()
            else public.gremlin_city_demands.next_discovery_at
        end,
        status = case
            when public.gremlin_city_demands.status = 'paused' then 'paused'
            else public.gremlin_city_demands.status
        end,
        updated_at = now();
    return result_key;
end;
$$;

create or replace function public.gremlin_places_due_for_live(p_limit integer default 25)
returns table(place_id text)
language sql
stable
security definer
set search_path = ''
as $$
    select catalog.place_id
    from public.gremlin_place_catalog catalog
    join public.places place on place.place_id = catalog.place_id
    left join public.place_live_movement movement on movement.place_id = catalog.place_id
    where catalog.state = 'approved'
      and catalog.valid_media_count > 0
      and place.business_status = 'OPERATIONAL'
      and coalesce((catalog.approval_factors->>'movement_supported')::boolean, false)
      and coalesce(movement.outscraper_disabled, false) = false
      and coalesce(movement.next_attempt_at, '-infinity'::timestamptz) <= now()
      and (
          coalesce((place.current_opening_hours->>'openNow')::boolean, place.open_now, false)
      )
      and exists (
          select 1
          from public.area_place_links link
          join public.area_cache area on area.area_key = link.area_key
          where link.place_id = catalog.place_id
            and area.status = 'mapped'
            and coalesce(area.mapped_at, area.claimed_at) >= now() - interval '60 days'
      )
      and not exists (
          select 1
          from public.gremlin_provider_call_windows call
          where call.provider = 'outscraper'
            and call.operation = 'live_place'
            and call.place_id = catalog.place_id
            and call.window_start = date_trunc('hour', now())
      )
    order by
        coalesce(movement.ever_had_live, false) desc,
        catalog.quality_score desc,
        movement.fetched_at nulls first,
        catalog.place_id
    limit greatest(0, least(coalesce(p_limit, 25), 100));
$$;

create or replace function public.gremlin_areas_due_for_discovery(p_limit integer default 4)
returns table(area_key text, center_lat double precision, center_lng double precision)
language sql
stable
security definer
set search_path = ''
as $$
    select demand.area_key, demand.center_lat, demand.center_lng
    from public.gremlin_city_demands demand
    where demand.status <> 'paused'
      and demand.last_demand_at >= now() - interval '30 days'
      and demand.next_discovery_at <= now()
      and not exists (
          select 1
          from public.gremlin_provider_call_windows call
          where call.provider = 'google_places'
            and call.operation = 'nearby_discovery'
            and call.area_key = demand.area_key
            and call.window_start = date_trunc('day', now())
      )
    order by demand.last_demand_at desc, demand.demand_count desc, demand.area_key
    limit greatest(0, least(coalesce(p_limit, 4), 20));
$$;

-- Existing mapped areas are legitimate shared demand and seed the scheduler
-- without deleting or rewriting catalog data.
insert into public.gremlin_city_demands (
    area_key, center_lat, center_lng, radius_m, demand_count,
    last_demand_at, next_discovery_at, last_discovery_at, status
)
select area.area_key, area.center_lat, area.center_lng, area.radius_m, 1,
       coalesce(area.mapped_at, area.claimed_at),
       coalesce(area.mapped_at, area.claimed_at) + interval '60 days',
       area.mapped_at,
       case when area.status = 'mapped' then 'mapped' else 'deferred' end
from public.area_cache area
on conflict (area_key) do nothing;

revoke all on function public.gremlin_register_city_demand(double precision, double precision, text) from public, anon, authenticated;
revoke all on function public.gremlin_places_due_for_live(integer) from public, anon, authenticated;
revoke all on function public.gremlin_areas_due_for_discovery(integer) from public, anon, authenticated;
grant execute on function public.gremlin_register_city_demand(double precision, double precision, text) to service_role;
grant execute on function public.gremlin_places_due_for_live(integer) to service_role;
grant execute on function public.gremlin_areas_due_for_discovery(integer) to service_role;

-- Replace only jobs owned by this migration. Their request secret stays in Vault
-- and is injected by PostgreSQL at execution time.
do $$
declare
    existing_job bigint;
begin
    for existing_job in
        select jobid from cron.job
        where jobname in ('gremlin-hourly-movement', 'gremlin-catalog-demand')
    loop
        perform cron.unschedule(existing_job);
    end loop;
end;
$$;

select cron.schedule(
    'gremlin-hourly-movement',
    '7 * * * *',
    $job$
    select net.http_post(
        url := 'https://nqdkjhvpchosgmdnaacf.supabase.co/functions/v1/gremlin-jobs',
        headers := jsonb_build_object(
            'content-type', 'application/json',
            'x-gremlin-job-secret', (
                select decrypted_secret from vault.decrypted_secrets
                where name = 'GREMLIN_JOB_SECRET' limit 1
            )
        ),
        body := '{"action":"hourly_movement"}'::jsonb,
        timeout_milliseconds := 120000
    );
    $job$
);

select cron.schedule(
    'gremlin-catalog-demand',
    '*/15 * * * *',
    $job$
    select net.http_post(
        url := 'https://nqdkjhvpchosgmdnaacf.supabase.co/functions/v1/gremlin-jobs',
        headers := jsonb_build_object(
            'content-type', 'application/json',
            'x-gremlin-job-secret', (
                select decrypted_secret from vault.decrypted_secrets
                where name = 'GREMLIN_JOB_SECRET' limit 1
            )
        ),
        body := '{"action":"catalog_demand"}'::jsonb,
        timeout_milliseconds := 120000
    );
    $job$
);
