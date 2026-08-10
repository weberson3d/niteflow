-- Production hardening for Gremlin's service-role database boundary.
-- Firebase identities are verified by Edge Functions; user_id arguments below
-- must always come from the verified token, never from an untrusted body field.

begin;

-- Vault access is deliberately a scalar, exact-name lookup. The Vault schemas
-- are fully qualified and no caller-controlled identifier is evaluated.
create or replace function public.get_edge_secret(p_name text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
    secret_value text;
begin
    if p_name is null or p_name !~ '^[A-Z][A-Z0-9_]{1,127}$' then
        raise exception 'invalid_secret_name';
    end if;

    select secret.decrypted_secret::text
      into secret_value
      from vault.decrypted_secrets secret
     where secret.name = p_name
     order by secret.created_at desc, secret.id desc
     limit 1;
    return secret_value;
end;
$$;

revoke all on function public.get_edge_secret(text) from public, anon, authenticated;
grant execute on function public.get_edge_secret(text) to service_role;

insert into public.gremlin_provider_policies (
    provider, operation, enabled, daily_call_limit, window_minutes,
    static_ttl, empty_retry, max_consecutive_empty
) values (
    'google_places', 'photo_media', true, 150, 10080,
    interval '30 days', interval '7 days', 3
)
on conflict (provider, operation) do update set
    daily_call_limit = excluded.daily_call_limit,
    window_minutes = excluded.window_minutes,
    static_ttl = excluded.static_ttl,
    empty_retry = excluded.empty_retry,
    max_consecutive_empty = excluded.max_consecutive_empty,
    updated_at = now();

-- Fixed-window buckets are bounded both in accepted parameters and retention.
create table if not exists public.gremlin_api_rate_buckets (
    user_id text not null,
    api_name text not null check (api_name ~ '^[a-z][a-z0-9_]{1,63}$'),
    bucket_start timestamptz not null,
    bucket_seconds integer not null check (bucket_seconds between 10 and 86400),
    request_count integer not null check (request_count between 0 and 10000),
    expires_at timestamptz not null,
    updated_at timestamptz not null default now(),
    primary key (user_id, api_name, bucket_start, bucket_seconds)
);

create index if not exists gremlin_api_rate_buckets_expiry_idx
    on public.gremlin_api_rate_buckets(expires_at);
alter table public.gremlin_api_rate_buckets enable row level security;
revoke all on public.gremlin_api_rate_buckets from public, anon, authenticated;
grant select, insert, update, delete on public.gremlin_api_rate_buckets to service_role;

create or replace function public.gremlin_consume_api_rate_limit(
    p_user_id text,
    p_api_name text,
    p_limit integer,
    p_window_seconds integer,
    p_cost integer default 1,
    p_at timestamptz default now()
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    normalized_user text := nullif(left(trim(coalesce(p_user_id, '')), 160), '');
    normalized_api text := lower(nullif(left(trim(coalesce(p_api_name, '')), 64), ''));
    safe_limit integer := greatest(1, least(coalesce(p_limit, 1), 1000));
    safe_window integer := greatest(10, least(coalesce(p_window_seconds, 60), 86400));
    safe_cost integer := greatest(1, least(coalesce(p_cost, 1), 100));
    effective_at timestamptz := coalesce(p_at, now());
    normalized_bucket timestamptz;
    resulting_count integer;
begin
    if normalized_user is null or normalized_api is null
       or normalized_api !~ '^[a-z][a-z0-9_]{1,63}$' then
        raise exception 'invalid_rate_limit_scope';
    end if;
    if p_limit is distinct from safe_limit
       or p_window_seconds is distinct from safe_window
       or p_cost is distinct from safe_cost then
        raise exception 'rate_limit_parameters_out_of_bounds';
    end if;

    normalized_bucket := to_timestamp(
        floor(extract(epoch from effective_at) / safe_window) * safe_window
    );
    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtext(normalized_user), pg_catalog.hashtext(normalized_api || ':' || normalized_bucket::text)
    );

    insert into public.gremlin_api_rate_buckets (
        user_id, api_name, bucket_start, bucket_seconds,
        request_count, expires_at, updated_at
    ) values (
        normalized_user, normalized_api, normalized_bucket, safe_window,
        safe_cost, normalized_bucket + pg_catalog.make_interval(secs => safe_window * 2), now()
    )
    on conflict (user_id, api_name, bucket_start, bucket_seconds) do update set
        request_count = public.gremlin_api_rate_buckets.request_count + excluded.request_count,
        updated_at = now()
    where public.gremlin_api_rate_buckets.request_count + excluded.request_count <= safe_limit
    returning request_count into resulting_count;

    if resulting_count is null then
        select bucket.request_count into resulting_count
        from public.gremlin_api_rate_buckets bucket
        where bucket.user_id = normalized_user
          and bucket.api_name = normalized_api
          and bucket.bucket_start = normalized_bucket
          and bucket.bucket_seconds = safe_window;
        return jsonb_build_object(
            'allowed', false, 'remaining', 0,
            'count', resulting_count, 'limit', safe_limit,
            'reset_at', normalized_bucket + pg_catalog.make_interval(secs => safe_window)
        );
    end if;

    return jsonb_build_object(
        'allowed', true, 'remaining', greatest(0, safe_limit - resulting_count),
        'count', resulting_count, 'limit', safe_limit,
        'reset_at', normalized_bucket + pg_catalog.make_interval(secs => safe_window)
    );
end;
$$;

revoke all on function public.gremlin_consume_api_rate_limit(text, text, integer, integer, integer, timestamptz)
    from public, anon, authenticated;
grant execute on function public.gremlin_consume_api_rate_limit(text, text, integer, integer, integer, timestamptz)
    to service_role;

-- Recommendation writes become idempotent when the Edge Function forwards the
-- client-generated event id. A generated default keeps internal server events valid.
alter table public.gremlin_recommendation_signals
    add column if not exists event_id text;
update public.gremlin_recommendation_signals
set event_id = id::text
where event_id is null;
alter table public.gremlin_recommendation_signals
    alter column event_id set default gen_random_uuid()::text,
    alter column event_id set not null;
create unique index if not exists gremlin_recommendation_signals_user_event_uidx
    on public.gremlin_recommendation_signals(user_id, event_id);

-- City demand records one verified user at most once per cell/day and applies
-- a separate API bucket before increasing shared demand.
create table if not exists public.gremlin_city_demand_requests (
    user_id text not null,
    area_key text not null references public.gremlin_city_demands(area_key) on delete cascade,
    demand_date date not null,
    requested_at timestamptz not null default now(),
    primary key (user_id, area_key, demand_date)
);
create index if not exists gremlin_city_demand_requests_date_idx
    on public.gremlin_city_demand_requests(demand_date, area_key);
alter table public.gremlin_city_demand_requests enable row level security;
revoke all on public.gremlin_city_demand_requests from public, anon, authenticated;
grant select, insert, delete on public.gremlin_city_demand_requests to service_role;

create or replace function public.gremlin_register_city_demand_for_user(
    p_user_id text,
    p_lat double precision,
    p_lng double precision,
    p_city_hint text default null,
    p_event_id text default null
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    rate jsonb;
    result_key text;
    inserted_count integer;
    normalized_event text := nullif(left(trim(coalesce(p_event_id, '')), 128), '');
begin
    rate := public.gremlin_consume_api_rate_limit(
        p_user_id, 'city_demand', 12, 3600, 1, now()
    );
    if not (rate->>'allowed')::boolean then
        return rate || jsonb_build_object('registered', false, 'reason', 'rate_limited');
    end if;

    result_key := public.gremlin_register_city_demand(p_lat, p_lng, p_city_hint);
    insert into public.gremlin_city_demand_requests(user_id, area_key, demand_date)
    values (left(trim(p_user_id), 160), result_key, (timezone('UTC', now()))::date)
    on conflict do nothing;
    get diagnostics inserted_count = row_count;

    if inserted_count = 0 then
        return rate || jsonb_build_object(
            'registered', false, 'reason', 'duplicate_user_cell_day', 'area_key', result_key
        );
    end if;

    -- The compatibility RPC already touched the row. Only distinct user/day
    -- requests influence priority, capped to prevent a hot cell monopolizing work.
    update public.gremlin_city_demands
       set demand_count = least(10000, demand_count + 1),
           last_demand_at = now(), updated_at = now()
     where area_key = result_key;
    return rate || jsonb_build_object(
        'registered', true, 'area_key', result_key, 'event_id', normalized_event
    );
end;
$$;

create or replace function public.gremlin_areas_due_for_discovery(p_limit integer default 4)
returns table(area_key text, center_lat double precision, center_lng double precision)
language sql
stable
security definer
set search_path = ''
as $$
    with due as (
        select demand.*,
               row_number() over (
                   partition by coalesce(nullif(public.gremlin_normalize_place_name(demand.city_hint), ''), demand.area_key)
                   order by demand.last_discovery_at nulls first,
                            demand.last_demand_at desc, demand.area_key
               ) as city_turn
        from public.gremlin_city_demands demand
        where demand.status <> 'paused'
          and demand.last_demand_at >= now() - interval '30 days'
          and demand.next_discovery_at <= now()
          and not exists (
              select 1 from public.gremlin_provider_call_windows call
              where call.provider = 'google_places'
                and call.operation = 'nearby_discovery'
                and call.area_key = demand.area_key
                and call.window_start = date_trunc('day', now())
          )
    )
    select due.area_key, due.center_lat, due.center_lng
    from due
    order by due.city_turn,
             due.last_discovery_at nulls first,
             least(due.demand_count, 100) desc,
             due.last_demand_at desc,
             due.area_key
    limit greatest(0, least(coalesce(p_limit, 4), 20));
$$;

revoke all on function public.gremlin_register_city_demand_for_user(text, double precision, double precision, text, text)
    from public, anon, authenticated;
revoke all on function public.gremlin_areas_due_for_discovery(integer) from public, anon, authenticated;
grant execute on function public.gremlin_register_city_demand_for_user(text, double precision, double precision, text, text)
    to service_role;
grant execute on function public.gremlin_areas_due_for_discovery(integer) to service_role;

-- A client report is evidence, never a destructive decision. Only three
-- distinct verified identities plus a server-side object check can break media.
alter table public.gremlin_place_media_assets
    add column if not exists server_verification_state text not null default 'not_requested',
    add column if not exists server_verified_at timestamptz,
    add column if not exists server_verification_error text;

do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.gremlin_place_media_assets'::regclass
          and conname = 'gremlin_media_server_verification_check'
    ) then
        alter table public.gremlin_place_media_assets
            add constraint gremlin_media_server_verification_check
            check (server_verification_state in ('not_requested', 'pending', 'verified_ok', 'verified_failed'));
    end if;
end;
$$;

create table if not exists public.gremlin_media_failure_reports (
    id uuid primary key default gen_random_uuid(),
    media_asset_id uuid not null references public.gremlin_place_media_assets(id) on delete cascade,
    reporter_id text not null references public.social_profiles(user_id) on delete cascade,
    event_id text not null,
    http_status integer check (http_status is null or http_status between 100 and 599),
    failure_kind text not null default 'load_failed'
        check (failure_kind in ('load_failed', 'not_found', 'decode_failed', 'wrong_content')),
    verification_state text not null default 'pending'
        check (verification_state in ('pending', 'confirmed', 'rejected')),
    created_at timestamptz not null default now(),
    verified_at timestamptz,
    unique (media_asset_id, reporter_id),
    unique (reporter_id, event_id)
);
create index if not exists gremlin_media_failure_reports_pending_idx
    on public.gremlin_media_failure_reports(media_asset_id, verification_state, created_at)
    where verification_state = 'pending';
alter table public.gremlin_media_failure_reports enable row level security;
revoke all on public.gremlin_media_failure_reports from public, anon, authenticated;
grant select, insert, update, delete on public.gremlin_media_failure_reports to service_role;

create or replace function public.gremlin_report_media_failure(
    p_user_id text,
    p_event_id text,
    p_media_asset_id uuid,
    p_http_status integer default null,
    p_failure_kind text default 'load_failed'
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    rate jsonb;
    report_id uuid;
    distinct_reports integer;
begin
    if nullif(trim(coalesce(p_event_id, '')), '') is null
       or char_length(p_event_id) > 128
       or p_http_status is not null and p_http_status not between 100 and 599
       or p_failure_kind not in ('load_failed', 'not_found', 'decode_failed', 'wrong_content') then
        raise exception 'invalid_media_failure_report';
    end if;
    if not exists (select 1 from public.social_profiles profile where profile.user_id = p_user_id) then
        raise exception 'unknown_media_reporter';
    end if;

    rate := public.gremlin_consume_api_rate_limit(p_user_id, 'media_failure', 20, 3600, 1, now());
    if not (rate->>'allowed')::boolean then
        return rate || jsonb_build_object('accepted', false, 'reason', 'rate_limited');
    end if;

    insert into public.gremlin_media_failure_reports (
        media_asset_id, reporter_id, event_id, http_status, failure_kind
    ) values (
        p_media_asset_id, left(trim(p_user_id), 160), left(trim(p_event_id), 128),
        p_http_status, p_failure_kind
    )
    on conflict (media_asset_id, reporter_id) do update set
        http_status = excluded.http_status,
        failure_kind = excluded.failure_kind
    returning id into report_id;

    update public.gremlin_place_media_assets
       set server_verification_state = case
               when server_verification_state = 'verified_failed' then server_verification_state
               else 'pending' end,
           next_check_at = least(coalesce(next_check_at, now()), now()),
           updated_at = now()
     where id = p_media_asset_id;

    select count(distinct report.reporter_id)::integer into distinct_reports
    from public.gremlin_media_failure_reports report
    where report.media_asset_id = p_media_asset_id
      and report.verification_state = 'pending';
    return rate || jsonb_build_object(
        'accepted', true, 'report_id', report_id,
        'distinct_reports', distinct_reports, 'verification_required', true
    );
end;
$$;

create or replace function public.gremlin_verify_media_failure(
    p_media_asset_id uuid,
    p_failed boolean,
    p_http_status integer default null,
    p_error text default null
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    distinct_reports integer;
    affected_place_id text;
begin
    if p_http_status is not null and p_http_status not between 100 and 599 then
        raise exception 'invalid_media_http_status';
    end if;
    select count(distinct report.reporter_id)::integer into distinct_reports
    from public.gremlin_media_failure_reports report
    where report.media_asset_id = p_media_asset_id
      and report.verification_state = 'pending';

    if coalesce(p_failed, false) and distinct_reports < 3 then
        raise exception 'distinct_media_reports_required';
    end if;

    update public.gremlin_place_media_assets
       set server_verification_state = case when p_failed then 'verified_failed' else 'verified_ok' end,
           server_verified_at = now(),
           server_verification_error = left(p_error, 500),
           validation_state = case when p_failed then 'broken' else validation_state end,
           validation_reason = case when p_failed then 'server_verified_runtime_failure' else validation_reason end,
           last_http_status = p_http_status,
           failure_count = failure_count + case when p_failed then 1 else 0 end,
           next_check_at = case when p_failed then now() + interval '1 day' else now() + interval '30 days' end,
           updated_at = now()
     where id = p_media_asset_id
     returning place_id into affected_place_id;
    if affected_place_id is null then return false; end if;

    update public.gremlin_media_failure_reports
       set verification_state = case when p_failed then 'confirmed' else 'rejected' end,
           verified_at = now()
     where media_asset_id = p_media_asset_id and verification_state = 'pending';

    if p_failed and not exists (
        select 1
        from public.gremlin_place_media_assets media
        join storage.objects object
          on object.bucket_id = media.storage_bucket and object.name = media.storage_path
        where media.place_id = affected_place_id
          and media.validation_state = 'valid'
          and coalesce(nullif(object.metadata->>'mimetype', ''), media.mime_type, '') like 'image/%'
    ) then
        update public.gremlin_place_catalog
           set state = 'hidden_no_media', state_reason = 'all_media_unavailable',
               valid_media_count = 0, hidden_at = coalesce(hidden_at, now()),
               next_evaluation_at = now() + interval '1 day', updated_at = now()
         where place_id = affected_place_id and not manual_override;
    end if;
    return p_failed;
end;
$$;

-- Compatibility endpoint: queue verification only. It can no longer hide an asset.
create or replace function public.gremlin_mark_media_failure(
    p_media_asset_id uuid,
    p_http_status integer default null
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
    if p_http_status is not null and p_http_status not between 100 and 599 then
        raise exception 'invalid_media_http_status';
    end if;
    update public.gremlin_place_media_assets
       set server_verification_state = case
               when server_verification_state = 'verified_failed' then server_verification_state
               else 'pending' end,
           last_http_status = p_http_status,
           next_check_at = least(coalesce(next_check_at, now()), now()),
           updated_at = now()
     where id = p_media_asset_id;
    return false;
end;
$$;

revoke all on function public.gremlin_report_media_failure(text, text, uuid, integer, text)
    from public, anon, authenticated;
revoke all on function public.gremlin_verify_media_failure(uuid, boolean, integer, text)
    from public, anon, authenticated;
revoke all on function public.gremlin_mark_media_failure(uuid, integer)
    from public, anon, authenticated;
grant execute on function public.gremlin_report_media_failure(text, text, uuid, integer, text) to service_role;
grant execute on function public.gremlin_verify_media_failure(uuid, boolean, integer, text) to service_role;
grant execute on function public.gremlin_mark_media_failure(uuid, integer) to service_role;

-- Presence is explicit proof state. Manual/route visits and unlinked content are
-- retained as product history, but cannot contribute movement evidence.
alter table public.gremlin_visits
    add column if not exists verification_state text not null default 'unverified',
    add column if not exists presence_proof_id text,
    add column if not exists verified_distance_m integer,
    add column if not exists verified_at timestamptz;
alter table public.gremlin_pulse_reports
    add column if not exists verification_state text not null default 'unverified',
    add column if not exists proof_post_id uuid references public.gremlin_posts(id) on delete set null;

do $$
begin
    if not exists (select 1 from pg_constraint where conrelid = 'public.gremlin_visits'::regclass and conname = 'gremlin_visits_verification_state_check') then
        alter table public.gremlin_visits add constraint gremlin_visits_verification_state_check
            check (verification_state in ('unverified', 'verified', 'rejected'));
    end if;
    if not exists (select 1 from pg_constraint where conrelid = 'public.gremlin_visits'::regclass and conname = 'gremlin_visits_verified_proof_check') then
        alter table public.gremlin_visits add constraint gremlin_visits_verified_proof_check check (
            verification_state <> 'verified' or (
                confirmation_method = 'location' and presence_proof_id is not null
                and verified_distance_m between 0 and 250 and verified_at is not null
            )
        );
    end if;
    if not exists (select 1 from pg_constraint where conrelid = 'public.gremlin_pulse_reports'::regclass and conname = 'gremlin_pulse_verification_state_check') then
        alter table public.gremlin_pulse_reports add constraint gremlin_pulse_verification_state_check
            check (verification_state in ('unverified', 'verified', 'rejected'));
    end if;
end;
$$;

create or replace function public.gremlin_enforce_pulse_proof()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    new.verification_state := 'unverified';
    if new.visit_id is not null and exists (
        select 1 from public.gremlin_visits visit
        where visit.id = new.visit_id and visit.user_id = new.user_id
          and visit.place_id = new.place_id and visit.verification_state = 'verified'
          and visit.verified_at >= new.reported_at - interval '12 hours'
    ) then
        new.verification_state := 'verified';
    elsif new.proof_post_id is not null and exists (
        select 1 from public.gremlin_posts post
        where post.id = new.proof_post_id and post.user_id = new.user_id
          and post.place_id = new.place_id and post.verified_visit
          and post.proximity_confirmed and post.location_distance_m between 0 and 250
          and post.created_at >= new.reported_at - interval '15 minutes'
    ) then
        new.verification_state := 'verified';
    end if;
    return new;
end;
$$;

drop trigger if exists gremlin_enforce_pulse_proof_trigger on public.gremlin_pulse_reports;
create trigger gremlin_enforce_pulse_proof_trigger
before insert or update of user_id, place_id, visit_id, proof_post_id, reported_at, verification_state
on public.gremlin_pulse_reports
for each row execute function public.gremlin_enforce_pulse_proof();

create or replace function public.gremlin_mark_verified_content()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    new.verified_visit := exists (
        select 1 from public.gremlin_visits visit
        where visit.id = new.visit_id and visit.user_id = new.user_id
          and (new.place_id is null or visit.place_id = new.place_id)
          and visit.verification_state = 'verified'
    );
    if not new.verified_visit then
        new.proximity_confirmed := false;
        new.location_distance_m := null;
    end if;
    return new;
end;
$$;

create index if not exists gremlin_pulse_verified_place_recent_idx
    on public.gremlin_pulse_reports(place_id, reported_at desc, user_id)
    where verification_state = 'verified';
create index if not exists gremlin_visits_verified_place_recent_idx
    on public.gremlin_visits(place_id, verified_at desc)
    where verification_state = 'verified';

-- Historical provider movement expires after 30 days. Live classification still
-- requires its much shorter valid_until/current freshness window.
create or replace function public.gremlin_pulse_snapshot(p_place_id text)
returns table (
    movement_level integer, movement_label text, signal_type text,
    source_label text, confidence text, updated_at timestamptz,
    evidence_count integer, live_percent integer, estimated_percent integer
)
language sql
stable
security definer
set search_path = ''
as $$
with movement as (
    select row.*,
           case when row.fetched_at >= now() - interval '30 days'
                then public.gremlin_historical_percent_from_payload(row.live_payload, now()) end as habitual_percent
    from public.place_live_movement row
    where row.place_id = p_place_id
), community as (
    select avg(report.movement_level)::numeric as average_level,
           count(*)::integer as report_count,
           count(distinct report.user_id)::integer as distinct_people,
           max(report.reported_at) as last_report
    from public.gremlin_pulse_reports report
    where report.place_id = p_place_id
      and report.verification_state = 'verified'
      and report.reported_at >= now() - interval '3 hours'
), signals as (
    select case when movement.has_live_data and movement.live_percent between 0 and 100
                     and movement.fetched_at >= now() - interval '70 minutes'
                     and movement.valid_until > now() then movement.live_percent end as recent_live_percent,
           movement.habitual_percent, movement.fetched_at,
           community.average_level, community.report_count,
           community.distinct_people, community.last_report
    from community left join movement on true
), levels as (
    select signals.*,
           case when recent_live_percent < 30 then 1 when recent_live_percent < 55 then 2
                when recent_live_percent < 80 then 3 when recent_live_percent is not null then 4 end as live_level,
           case when habitual_percent < 30 then 1 when habitual_percent < 55 then 2
                when habitual_percent < 80 then 3 when habitual_percent is not null then 4 end as habitual_level
    from signals
), combined as (
    select levels.*,
           case when live_level is not null and average_level is not null then round(live_level * .70 + average_level * .30)::integer
                when live_level is not null then live_level
                when habitual_level is not null and average_level is not null then round(habitual_level * .60 + average_level * .40)::integer
                when habitual_level is not null then habitual_level
                when average_level is not null then round(average_level)::integer end as final_level
    from levels
)
select final_level,
       case when live_level is not null then case final_level
            when 1 then 'Ao vivo — tranquilo agora' when 2 then 'Ao vivo — movimento moderado'
            when 3 then 'Ao vivo — movimentado' when 4 then 'Ao vivo — muito movimentado' end
            when final_level is not null then 'Estimado para este horário' else '' end,
       case when live_level is not null then 'live' when habitual_level is not null then 'estimated'
            when average_level is not null then 'community' else 'insufficient' end,
       case when live_level is not null and average_level is not null then 'Outscraper + comunidade'
            when live_level is not null then 'Outscraper'
            when habitual_level is not null and average_level is not null then 'Movimento habitual + comunidade'
            when habitual_level is not null then 'Movimento habitual'
            when average_level is not null then 'Relato da comunidade' end,
       case when live_level is not null then 'alta' when distinct_people >= 3 then 'alta'
            when habitual_level is not null or distinct_people >= 2 then 'média' else 'baixa' end,
       greatest(case when live_level is not null or habitual_level is not null then fetched_at end, last_report),
       coalesce(report_count, 0) + case when live_level is not null then 1 else 0 end
           + case when habitual_level is not null then 1 else 0 end,
       recent_live_percent, habitual_percent
from combined;
$$;

revoke all on function public.gremlin_enforce_pulse_proof() from public, anon, authenticated;
revoke all on function public.gremlin_mark_verified_content() from public, anon, authenticated;
revoke all on function public.gremlin_pulse_snapshot(text) from public, anon, authenticated;
grant execute on function public.gremlin_pulse_snapshot(text) to service_role;

-- Stored feed rows carry an explicit expiry. Consumers should use the current
-- RPC below rather than reading historical batches as if they were live.
alter table public.gremlin_city_feed_items
    add column if not exists expires_at timestamptz,
    add column if not exists classification_observed_at timestamptz;

create or replace function public.gremlin_set_feed_item_expiry()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    batch_end timestamptz;
    movement_at timestamptz;
begin
    select batch.period_end into batch_end
    from public.gremlin_city_feed_batches batch where batch.id = new.batch_id;
    begin
        movement_at := nullif(new.metadata->>'movement_updated_at', '')::timestamptz;
    exception when others then
        movement_at := null;
    end;
    new.classification_observed_at := coalesce(movement_at, new.created_at, now());
    new.expires_at := case
        when new.item_kind = 'live_movement' then least(batch_end, coalesce(movement_at, now()) + interval '70 minutes')
        when new.item_kind = 'estimated_movement' then least(batch_end, coalesce(movement_at, now()) + interval '3 hours')
        else batch_end
    end;
    return new;
end;
$$;

drop trigger if exists gremlin_set_feed_item_expiry_trigger on public.gremlin_city_feed_items;
create trigger gremlin_set_feed_item_expiry_trigger
before insert or update of item_kind, metadata, batch_id
on public.gremlin_city_feed_items
for each row execute function public.gremlin_set_feed_item_expiry();

update public.gremlin_city_feed_items item
set expires_at = least(batch.period_end,
        case when item.item_kind = 'live_movement'
             then item.created_at + interval '70 minutes'
             else batch.period_end end),
    classification_observed_at = item.created_at
from public.gremlin_city_feed_batches batch
where batch.id = item.batch_id and item.expires_at is null;

create index if not exists gremlin_city_feed_items_expiry_idx
    on public.gremlin_city_feed_items(expires_at, batch_id);

create or replace function public.gremlin_current_city_feed_items(p_city_key text, p_limit integer default 50)
returns setof public.gremlin_city_feed_items
language sql
stable
security definer
set search_path = ''
as $$
    select item.*
    from public.gremlin_city_feed_items item
    join public.gremlin_city_feed_batches batch on batch.id = item.batch_id
    where batch.city_key = nullif(trim(p_city_key), '')
      and batch.period_start <= now() and batch.period_end > now()
      and item.expires_at > now()
      and (item.item_kind <> 'live_movement' or exists (
          select 1 from public.gremlin_pulse_snapshot(item.place_id) pulse
          where pulse.signal_type = 'live' and pulse.updated_at >= now() - interval '70 minutes'
      ))
      and public.gremlin_place_is_eligible(item.place_id)
    order by item.rank_score desc, item.created_at desc, item.id
    limit greatest(0, least(coalesce(p_limit, 50), 100));
$$;

revoke all on function public.gremlin_set_feed_item_expiry() from public, anon, authenticated;
revoke all on function public.gremlin_current_city_feed_items(text, integer) from public, anon, authenticated;
grant execute on function public.gremlin_current_city_feed_items(text, integer) to service_role;

-- Actual approval media means a valid database asset joined to a current
-- storage object. A current Google catalog claim and physical address are also
-- mandatory for every user-facing eligibility check.
create or replace function public.gremlin_actual_valid_media_count(p_place_id text)
returns integer
language sql
stable
security definer
set search_path = ''
as $$
    select count(distinct media.id)::integer
    from public.gremlin_place_media_assets media
    join storage.objects object
      on object.bucket_id = media.storage_bucket and object.name = media.storage_path
    where media.place_id = p_place_id
      and media.validation_state = 'valid'
      and coalesce(nullif(object.metadata->>'mimetype', ''), media.mime_type, '') like 'image/%';
$$;

create or replace function public.gremlin_place_passes_guardrails(candidate public.places)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1 from public.gremlin_place_catalog catalog
        where catalog.place_id = candidate.place_id and catalog.state = 'approved'
          and public.gremlin_is_allowed_place_type(candidate.primary_type)
          and not public.gremlin_is_blocked_place_name(candidate.name)
          and candidate.business_status = 'OPERATIONAL'
          and candidate.latitude between -90 and 90 and candidate.longitude between -180 and 180
          and coalesce(nullif(trim(candidate.formatted_address), ''),
                       nullif(trim(candidate.short_formatted_address), ''),
                       nullif(trim(candidate.vicinity), '')) is not null
          and public.gremlin_actual_valid_media_count(candidate.place_id) > 0
          and exists (
              select 1 from public.gremlin_source_records source
              where source.entity_kind = 'place' and source.entity_id = candidate.place_id
                and source.provider = 'google_places' and source.data_kind = 'catalog'
                and source.query_status = 'success' and source.expires_at > now()
          )
    );
$$;

create or replace function public.gremlin_enforce_catalog_mandatory_safety()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    candidate public.places%rowtype;
    has_candidate boolean;
    has_current_source boolean;
begin
    new.valid_media_count := public.gremlin_actual_valid_media_count(new.place_id);
    if new.state <> 'approved' then return new; end if;

    select * into candidate from public.places place where place.place_id = new.place_id;
    has_candidate := found;
    select exists (
        select 1 from public.gremlin_source_records source
        where source.entity_kind = 'place' and source.entity_id = new.place_id
          and source.provider = 'google_places' and source.data_kind = 'catalog'
          and source.query_status = 'success' and source.expires_at > now()
    ) into has_current_source;

    if new.valid_media_count = 0 then
        new.state := 'hidden_no_media';
        new.state_reason := 'no_current_storage_object';
        new.hidden_at := coalesce(new.hidden_at, now());
    elsif not has_candidate or candidate.business_status is distinct from 'OPERATIONAL'
       or candidate.latitude is null or candidate.longitude is null
       or candidate.latitude not between -90 and 90 or candidate.longitude not between -180 and 180
       or coalesce(nullif(trim(candidate.formatted_address), ''),
                   nullif(trim(candidate.short_formatted_address), ''),
                   nullif(trim(candidate.vicinity), '')) is null
       or not public.gremlin_is_allowed_place_type(candidate.primary_type)
       or public.gremlin_is_blocked_place_name(candidate.name)
       or not has_current_source then
        new.state := 'awaiting_refresh';
        new.state_reason := 'mandatory_safety_not_current';
    end if;
    return new;
end;
$$;

drop trigger if exists gremlin_enforce_catalog_mandatory_safety_trigger on public.gremlin_place_catalog;
create trigger gremlin_enforce_catalog_mandatory_safety_trigger
before insert or update of state, valid_media_count, place_id
on public.gremlin_place_catalog
for each row execute function public.gremlin_enforce_catalog_mandatory_safety();

-- Recompute persisted counts once at install; the trigger keeps later writes aligned.
update public.gremlin_place_catalog catalog
set valid_media_count = public.gremlin_actual_valid_media_count(catalog.place_id),
    updated_at = now();

create or replace function public.gremlin_place_is_eligible(requested_place_id text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    with requested as (
        select place.* from public.places place
        where place.place_id = requested_place_id and public.gremlin_place_passes_guardrails(place)
    )
    select exists (
        select 1 from requested place
        where not exists (
            select 1 from public.places duplicate
            where duplicate.place_id <> place.place_id
              and public.gremlin_place_passes_guardrails(duplicate)
              and public.gremlin_normalize_place_name(duplicate.name) = public.gremlin_normalize_place_name(place.name)
              and round(duplicate.latitude::numeric, 3) = round(place.latitude::numeric, 3)
              and round(duplicate.longitude::numeric, 3) = round(place.longitude::numeric, 3)
              and (coalesce(duplicate.user_ratings_total, 0), coalesce(duplicate.rating, 0), duplicate.place_id)
                  > (coalesce(place.user_ratings_total, 0), coalesce(place.rating, 0), place.place_id)
        )
    );
$$;

create or replace function public.gremlin_catalog_candidates(
    p_lat double precision,
    p_lng double precision,
    p_radius_km double precision,
    p_query text default ''
)
returns table(place jsonb, distance_km double precision)
language sql
stable
security definer
set search_path = ''
as $$
with parameters as (
    select p_lat requested_latitude, p_lng requested_longitude,
           greatest(.5::double precision, least(coalesce(p_radius_km, 15), 250)) radius_km,
           public.gremlin_fold_text(trim(coalesce(p_query, ''))) query
    where p_lat between -90 and 90 and p_lng between -180 and 180
      and p_lat not in ('Infinity'::float8, '-Infinity'::float8)
      and p_lng not in ('Infinity'::float8, '-Infinity'::float8)
), guarded as (
    select candidate as candidate_row,
           candidate.place_id, candidate.name, candidate.latitude, candidate.longitude,
           candidate.user_ratings_total, candidate.rating,
           parameters.radius_km,
           selected_media.id selected_media_asset_id,
           selected_media.public_url selected_media_url,
           6371.0088 * 2 * asin(least(1::double precision, sqrt(
               power(sin(radians(candidate.latitude - parameters.requested_latitude) / 2), 2) +
               cos(radians(parameters.requested_latitude)) * cos(radians(candidate.latitude)) *
               power(sin(radians(candidate.longitude - parameters.requested_longitude) / 2), 2)
           ))) calculated_distance_km
    from public.places candidate
    cross join parameters
    cross join lateral (
        select media.id, media.public_url
        from public.gremlin_place_media_assets media
        join storage.objects object on object.bucket_id = media.storage_bucket and object.name = media.storage_path
        where media.place_id = candidate.place_id and media.validation_state = 'valid'
          and coalesce(nullif(object.metadata->>'mimetype', ''), media.mime_type, '') like 'image/%'
        order by media.is_primary desc, media.validated_at desc nulls last, media.id limit 1
    ) selected_media
    where candidate.latitude between parameters.requested_latitude - parameters.radius_km / 110.574
                                 and parameters.requested_latitude + parameters.radius_km / 110.574
      and candidate.longitude between parameters.requested_longitude - parameters.radius_km / (111.320 * greatest(.01, cos(radians(parameters.requested_latitude))))
                                  and parameters.requested_longitude + parameters.radius_km / (111.320 * greatest(.01, cos(radians(parameters.requested_latitude))))
      and public.gremlin_place_passes_guardrails(candidate)
      and (parameters.query = '' or public.gremlin_fold_text(candidate.name) like '%' || parameters.query || '%'
           or public.gremlin_fold_text(candidate.primary_type_display_name) like '%' || parameters.query || '%'
           or public.gremlin_fold_text(coalesce(candidate.short_formatted_address, candidate.formatted_address, candidate.vicinity)) like '%' || parameters.query || '%')
), deduplicated as (
    select guarded.*, row_number() over (
        partition by public.gremlin_normalize_place_name(name), round(latitude::numeric, 3), round(longitude::numeric, 3)
        order by coalesce(user_ratings_total, 0) desc, coalesce(rating, 0) desc, place_id desc
    ) duplicate_rank
    from guarded where calculated_distance_km <= radius_km
)
select (to_jsonb(candidate_row) - 'id' - 'raw_json')
       || jsonb_build_object('media_asset_id', selected_media_asset_id, 'cover_photo_url', selected_media_url),
       round(calculated_distance_km::numeric, 3)::double precision
from deduplicated where duplicate_rank = 1
order by calculated_distance_km, coalesce(user_ratings_total, 0) desc, coalesce(rating, 0) desc;
$$;

create or replace function public.gremlin_small_city_top_n(p_safe_candidate_count integer)
returns integer
language sql
immutable
parallel safe
set search_path = ''
as $$
    select case when coalesce(p_safe_candidate_count, 0) <= 0 then 0
                when p_safe_candidate_count >= 25 then least(10, p_safe_candidate_count)
                else least(p_safe_candidate_count, greatest(3, ceil(sqrt(p_safe_candidate_count::numeric))::integer)) end;
$$;

create index if not exists places_operational_location_idx
    on public.places(latitude, longitude, place_id)
    where business_status = 'OPERATIONAL';
create index if not exists gremlin_catalog_safe_city_rank_idx
    on public.gremlin_place_catalog(city_key, quality_score desc, place_id)
    where state in ('candidate', 'pending_review', 'approved', 'rejected');
create index if not exists gremlin_source_current_place_idx
    on public.gremlin_source_records(entity_id, expires_at)
    where entity_kind = 'place' and provider = 'google_places' and data_kind = 'catalog' and query_status = 'success';

-- Reconciliation is an explicit job primitive. It repairs stale provider claims,
-- storage-backed counts, current eligibility, and promotes adaptive top-N only
-- from candidates that already pass every mandatory safety predicate.
create or replace function public.gremlin_reconcile_production_state(p_limit integer default 500)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    safe_limit integer := greatest(1, least(coalesce(p_limit, 500), 5000));
    stale_claims integer;
    stale_media integer;
    stale_sources integer;
    catalog_rows integer;
begin
    update public.gremlin_provider_call_windows call
       set status = 'error', error_message = 'claim_lease_expired', completed_at = now()
     where call.id in (
         select candidate.id from public.gremlin_provider_call_windows candidate
         where candidate.status = 'claimed' and candidate.created_at < now() - interval '15 minutes'
         order by candidate.created_at limit safe_limit for update skip locked
     );
    get diagnostics stale_claims = row_count;

    update public.gremlin_place_media_assets media
       set validation_state = case when media.validation_state = 'valid' then 'broken' else media.validation_state end,
           validation_reason = case when media.validation_state = 'valid' then 'storage_object_missing' else media.validation_reason end,
           server_verification_state = case when media.validation_state = 'valid' then 'verified_failed' else media.server_verification_state end,
           server_verified_at = case when media.validation_state = 'valid' then now() else media.server_verified_at end,
           next_check_at = now() + interval '1 day', updated_at = now()
     where media.id in (
         select candidate.id from public.gremlin_place_media_assets candidate
         where candidate.storage_bucket is not null and candidate.storage_path is not null
           and candidate.validation_state in ('valid', 'broken', 'needs_moderation')
           and not exists (select 1 from storage.objects object where object.bucket_id = candidate.storage_bucket and object.name = candidate.storage_path)
         order by candidate.updated_at limit safe_limit for update skip locked
     );
    get diagnostics stale_media = row_count;

    update public.gremlin_source_records source
       set query_status = 'expired', next_update_at = least(coalesce(source.next_update_at, now()), now()),
           updated_at = now()
     where source.id in (
         select candidate.id from public.gremlin_source_records candidate
         where candidate.expires_at < now() and candidate.query_status = 'success'
         order by candidate.expires_at limit safe_limit for update skip locked
     );
    get diagnostics stale_sources = row_count;

    update public.gremlin_place_catalog catalog
       set valid_media_count = public.gremlin_actual_valid_media_count(catalog.place_id),
           state = case when catalog.state = 'approved' and not exists (
                    select 1 from public.places place where place.place_id = catalog.place_id
                      and place.business_status = 'OPERATIONAL'
                      and coalesce(nullif(trim(place.formatted_address), ''), nullif(trim(place.short_formatted_address), ''), nullif(trim(place.vicinity), '')) is not null
                      and exists (select 1 from public.gremlin_source_records source where source.entity_kind = 'place' and source.entity_id = place.place_id
                          and source.provider = 'google_places' and source.data_kind = 'catalog' and source.query_status = 'success' and source.expires_at > now())
                      and public.gremlin_actual_valid_media_count(place.place_id) > 0
                ) then 'awaiting_refresh' else catalog.state end,
           state_reason = case when catalog.state = 'approved' and not public.gremlin_place_is_eligible(catalog.place_id)
                               then 'production_reconciliation_required' else catalog.state_reason end,
           updated_at = now()
     where catalog.place_id in (select candidate.place_id from public.gremlin_place_catalog candidate order by candidate.updated_at limit safe_limit);
    get diagnostics catalog_rows = row_count;

    -- Small-city promotion never bypasses type/name/address/status/source/media/fraud/duplicate rules.
    with mandatory_safe as (
        select catalog.place_id, catalog.city_key, catalog.quality_score,
               count(*) over (partition by catalog.city_key)::integer safe_count,
               row_number() over (partition by catalog.city_key order by catalog.quality_score desc, catalog.place_id) safe_rank
        from public.gremlin_place_catalog catalog
        join public.places place on place.place_id = catalog.place_id
        where catalog.candidate_count_city < 25 and not catalog.manual_override
          and catalog.open_fraud_reports = 0 and catalog.duplicate_of is null
          and catalog.state in ('candidate', 'pending_review', 'rejected', 'approved')
          and place.business_status = 'OPERATIONAL'
          and public.gremlin_is_allowed_place_type(place.primary_type)
          and not public.gremlin_is_blocked_place_name(place.name)
          and coalesce(nullif(trim(place.formatted_address), ''), nullif(trim(place.short_formatted_address), ''), nullif(trim(place.vicinity), '')) is not null
          and public.gremlin_actual_valid_media_count(place.place_id) > 0
          and exists (select 1 from public.gremlin_source_records source where source.entity_kind = 'place' and source.entity_id = place.place_id
              and source.provider = 'google_places' and source.data_kind = 'catalog' and source.query_status = 'success' and source.expires_at > now())
    )
    update public.gremlin_place_catalog catalog
       set state = 'approved', state_reason = 'adaptive_small_city_top_n',
           approved_at = coalesce(catalog.approved_at, now()), evaluated_at = now(), updated_at = now()
      from mandatory_safe safe
     where catalog.place_id = safe.place_id
       and safe.safe_rank <= public.gremlin_small_city_top_n(safe.safe_count);

    delete from public.gremlin_api_rate_buckets bucket
     where bucket.ctid in (
         select expired.ctid from public.gremlin_api_rate_buckets expired
         where expired.expires_at < now()
         order by expired.expires_at
         limit safe_limit
     );
    return jsonb_build_object(
        'stale_claims', stale_claims, 'stale_media', stale_media,
        'stale_sources', stale_sources, 'catalog_rows', catalog_rows
    );
end;
$$;

revoke all on function public.gremlin_actual_valid_media_count(text) from public, anon, authenticated;
revoke all on function public.gremlin_enforce_catalog_mandatory_safety() from public, anon, authenticated;
revoke all on function public.gremlin_place_passes_guardrails(public.places) from public, anon, authenticated;
revoke all on function public.gremlin_place_is_eligible(text) from public, anon, authenticated;
revoke all on function public.gremlin_catalog_candidates(double precision, double precision, double precision, text) from public, anon, authenticated;
revoke all on function public.gremlin_small_city_top_n(integer) from public, anon, authenticated;
revoke all on function public.gremlin_reconcile_production_state(integer) from public, anon, authenticated;
grant execute on function public.gremlin_actual_valid_media_count(text) to service_role;
grant execute on function public.gremlin_place_passes_guardrails(public.places) to service_role;
grant execute on function public.gremlin_place_is_eligible(text) to service_role;
grant execute on function public.gremlin_catalog_candidates(double precision, double precision, double precision, text) to service_role;
grant execute on function public.gremlin_small_city_top_n(integer) to service_role;
grant execute on function public.gremlin_reconcile_production_state(integer) to service_role;

-- Keep report types synchronized with all API values and require an id for
-- content-scoped reports.
alter table public.content_reports drop constraint if exists content_reports_content_type_check;
alter table public.content_reports add constraint content_reports_content_type_check check (
    content_type in ('user', 'message', 'story', 'event', 'post', 'comment', 'review', 'place', 'media_asset')
);
alter table public.content_reports drop constraint if exists content_reports_content_id_check;
alter table public.content_reports add constraint content_reports_content_id_check check (
    content_type = 'user' or nullif(trim(content_id), '') is not null
) not valid;

-- Upload reservations make signed URLs accountable before bytes are accepted.
create table if not exists public.gremlin_upload_reservations (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    event_id text not null,
    storage_bucket text not null default 'gremlin-media' check (storage_bucket = 'gremlin-media'),
    storage_path text not null unique,
    media_type text not null check (media_type in ('image', 'video')),
    mime_type text not null check (mime_type in ('image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'video/webm')),
    reserved_bytes bigint not null check (reserved_bytes between 1 and 52428800),
    actual_bytes bigint check (actual_bytes between 1 and 52428800),
    state text not null default 'reserved' check (state in ('reserved', 'uploaded', 'attached', 'cancelled', 'expired')),
    reserved_at timestamptz not null default now(),
    expires_at timestamptz not null,
    uploaded_at timestamptz,
    attached_at timestamptz,
    unique (user_id, event_id),
    check (storage_path = user_id || '/' || id::text || case media_type when 'video' then '.mp4' else '.jpg' end)
);
create index if not exists gremlin_upload_reservations_active_idx
    on public.gremlin_upload_reservations(user_id, expires_at)
    where state in ('reserved', 'uploaded');
create index if not exists gremlin_upload_reservations_cleanup_idx
    on public.gremlin_upload_reservations(expires_at, state);
alter table public.gremlin_upload_reservations enable row level security;
revoke all on public.gremlin_upload_reservations from public, anon, authenticated;
grant select, insert, update, delete on public.gremlin_upload_reservations to service_role;

alter table public.gremlin_post_media
    add column if not exists upload_reservation_id uuid unique
        references public.gremlin_upload_reservations(id) on delete restrict;

create or replace function public.gremlin_reserve_upload(
    p_user_id text,
    p_event_id text,
    p_media_type text,
    p_mime_type text,
    p_bytes bigint
)
returns public.gremlin_upload_reservations
language plpgsql
security definer
set search_path = ''
as $$
declare
    result public.gremlin_upload_reservations%rowtype;
    reservation_id uuid := gen_random_uuid();
    daily_bytes bigint;
    active_count integer;
    extension text;
begin
    if nullif(trim(coalesce(p_user_id, '')), '') is null
       or nullif(trim(coalesce(p_event_id, '')), '') is null or char_length(p_event_id) > 128
       or p_media_type not in ('image', 'video')
       or p_mime_type not in ('image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'video/webm')
       or (p_media_type = 'image' and p_mime_type not like 'image/%')
       or (p_media_type = 'video' and p_mime_type not like 'video/%')
       or p_bytes not between 1 and 52428800 then
        raise exception 'invalid_upload_reservation';
    end if;
    perform pg_advisory_xact_lock(hashtext('upload:' || p_user_id));
    select coalesce(sum(reservation.reserved_bytes), 0),
           count(*) filter (where reservation.state in ('reserved', 'uploaded') and reservation.expires_at > now())::integer
      into daily_bytes, active_count
      from public.gremlin_upload_reservations reservation
     where reservation.user_id = p_user_id and reservation.reserved_at >= now() - interval '24 hours';
    if daily_bytes + p_bytes > 209715200 then raise exception 'daily_upload_quota_exceeded'; end if;
    if active_count >= 10 then raise exception 'active_upload_quota_exceeded'; end if;

    extension := case when p_media_type = 'video' then '.mp4' else '.jpg' end;
    insert into public.gremlin_upload_reservations (
        id, user_id, event_id, storage_path, media_type, mime_type,
        reserved_bytes, expires_at
    ) values (
        reservation_id, left(trim(p_user_id), 160), left(trim(p_event_id), 128),
        left(trim(p_user_id), 160) || '/' || reservation_id::text || extension,
        p_media_type, p_mime_type, p_bytes, now() + interval '15 minutes'
    )
    on conflict (user_id, event_id) do update set event_id = excluded.event_id
    returning * into result;
    return result;
end;
$$;

create or replace function public.gremlin_complete_upload(p_user_id text, p_reservation_id uuid)
returns public.gremlin_upload_reservations
language plpgsql
security definer
set search_path = ''
as $$
declare
    result public.gremlin_upload_reservations%rowtype;
    object_size bigint;
    object_mime text;
begin
    select nullif(object.metadata->>'size', '')::bigint,
           object.metadata->>'mimetype'
      into object_size, object_mime
      from public.gremlin_upload_reservations reservation
      join storage.objects object on object.bucket_id = reservation.storage_bucket and object.name = reservation.storage_path
     where reservation.id = p_reservation_id and reservation.user_id = p_user_id
       and reservation.state = 'reserved' and reservation.expires_at > now();
    if object_size is null then raise exception 'reserved_upload_missing'; end if;

    update public.gremlin_upload_reservations
       set state = 'uploaded', actual_bytes = object_size, uploaded_at = now()
     where id = p_reservation_id and user_id = p_user_id and state = 'reserved'
       and object_size <= reserved_bytes and object_mime = mime_type
    returning * into result;
    if result.id is null then raise exception 'uploaded_object_mismatch'; end if;
    return result;
end;
$$;

create or replace function public.gremlin_require_upload_reservation()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    post_owner text;
begin
    select post.user_id into post_owner from public.gremlin_posts post where post.id = new.post_id;
    if new.upload_reservation_id is null or not exists (
        select 1 from public.gremlin_upload_reservations reservation
        where reservation.id = new.upload_reservation_id and reservation.user_id = post_owner
          and reservation.storage_path = new.storage_path and reservation.media_type = new.media_type
          and reservation.state = 'uploaded' and reservation.expires_at > now()
    ) then
        raise exception 'valid_upload_reservation_required';
    end if;
    update public.gremlin_upload_reservations
       set state = 'attached', attached_at = now()
     where id = new.upload_reservation_id and state = 'uploaded';
    return new;
end;
$$;

drop trigger if exists gremlin_require_upload_reservation_trigger on public.gremlin_post_media;
create trigger gremlin_require_upload_reservation_trigger
before insert on public.gremlin_post_media
for each row execute function public.gremlin_require_upload_reservation();

create or replace function public.gremlin_expire_upload_reservations(p_limit integer default 500)
returns table(reservation_id uuid, storage_bucket text, storage_path text)
language plpgsql
security definer
set search_path = ''
as $$
begin
    return query
    update public.gremlin_upload_reservations reservation
       set state = 'expired'
     where reservation.id in (
         select candidate.id from public.gremlin_upload_reservations candidate
         where candidate.state in ('reserved', 'uploaded') and candidate.expires_at <= now()
         order by candidate.expires_at
         limit greatest(1, least(coalesce(p_limit, 500), 5000))
         for update skip locked
     )
    returning reservation.id, reservation.storage_bucket, reservation.storage_path;
end;
$$;

revoke all on function public.gremlin_reserve_upload(text, text, text, text, bigint) from public, anon, authenticated;
revoke all on function public.gremlin_complete_upload(text, uuid) from public, anon, authenticated;
revoke all on function public.gremlin_require_upload_reservation() from public, anon, authenticated;
revoke all on function public.gremlin_expire_upload_reservations(integer) from public, anon, authenticated;
grant execute on function public.gremlin_reserve_upload(text, text, text, text, bigint) to service_role;
grant execute on function public.gremlin_complete_upload(text, uuid) to service_role;
grant execute on function public.gremlin_expire_upload_reservations(integer) to service_role;

-- Defense in depth for all newly introduced tables. service_role bypasses RLS;
-- no client role receives direct table or function access.
revoke all on public.gremlin_recommendation_signals from public, anon, authenticated;
revoke all on public.gremlin_pulse_reports from public, anon, authenticated;
revoke all on public.gremlin_visits from public, anon, authenticated;
revoke all on public.gremlin_post_media from public, anon, authenticated;

commit;
