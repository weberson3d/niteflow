-- Shared provider budget and idempotency. Provider calls are city/place scoped,
-- never user scoped, and are claimed before any billable HTTP request.

create table if not exists public.gremlin_provider_policies (
    provider text not null check (provider in ('google_places', 'outscraper')),
    operation text not null,
    enabled boolean not null default true,
    daily_call_limit integer not null check (daily_call_limit >= 0),
    window_minutes integer not null check (window_minutes between 1 and 10080),
    static_ttl interval not null default interval '30 days',
    empty_retry interval not null default interval '7 days',
    max_consecutive_empty integer not null default 3 check (max_consecutive_empty >= 1),
    updated_at timestamptz not null default now(),
    primary key (provider, operation)
);

insert into public.gremlin_provider_policies (
    provider, operation, enabled, daily_call_limit, window_minutes,
    static_ttl, empty_retry, max_consecutive_empty
) values
    ('google_places', 'nearby_discovery', true, 100, 1440, interval '30 days', interval '1 day', 3),
    ('outscraper', 'live_place', true, 250, 60, interval '1 hour', interval '7 days', 3)
on conflict (provider, operation) do update set
    daily_call_limit = excluded.daily_call_limit,
    window_minutes = excluded.window_minutes,
    static_ttl = excluded.static_ttl,
    empty_retry = excluded.empty_retry,
    max_consecutive_empty = excluded.max_consecutive_empty,
    updated_at = now();

create table if not exists public.gremlin_provider_call_windows (
    id uuid primary key default gen_random_uuid(),
    provider text not null,
    operation text not null,
    place_id text references public.places(place_id) on delete set null,
    area_key text,
    scope_key text generated always as (coalesce(place_id, area_key, 'global')) stored,
    window_start timestamptz not null,
    window_end timestamptz not null,
    reason text not null check (char_length(trim(reason)) between 3 and 120),
    requested_fields text[] not null default '{}'::text[],
    status text not null default 'claimed'
        check (status in ('claimed', 'success', 'empty', 'error', 'skipped')),
    skip_reason text,
    http_status integer,
    duration_ms integer,
    error_message text,
    created_at timestamptz not null default now(),
    completed_at timestamptz,
    unique (provider, operation, scope_key, window_start),
    foreign key (provider, operation)
        references public.gremlin_provider_policies(provider, operation)
        on update cascade on delete restrict
);

create index if not exists gremlin_provider_windows_status_idx
    on public.gremlin_provider_call_windows(provider, operation, status, window_start desc);
create index if not exists gremlin_provider_windows_place_idx
    on public.gremlin_provider_call_windows(place_id, window_start desc)
    where place_id is not null;

create table if not exists public.gremlin_provider_daily_usage (
    usage_date date not null,
    provider text not null,
    operation text not null,
    calls integer not null default 0 check (calls >= 0),
    successes integer not null default 0 check (successes >= 0),
    empty_results integer not null default 0 check (empty_results >= 0),
    errors integer not null default 0 check (errors >= 0),
    skipped integer not null default 0 check (skipped >= 0),
    updated_at timestamptz not null default now(),
    primary key (usage_date, provider, operation),
    foreign key (provider, operation)
        references public.gremlin_provider_policies(provider, operation)
        on update cascade on delete restrict
);

alter table public.gremlin_provider_policies enable row level security;
alter table public.gremlin_provider_call_windows enable row level security;
alter table public.gremlin_provider_daily_usage enable row level security;
revoke all on public.gremlin_provider_policies from anon, authenticated;
revoke all on public.gremlin_provider_call_windows from anon, authenticated;
revoke all on public.gremlin_provider_daily_usage from anon, authenticated;
grant select, insert, update on public.gremlin_provider_policies to service_role;
grant select, insert, update on public.gremlin_provider_call_windows to service_role;
grant select, insert, update on public.gremlin_provider_daily_usage to service_role;

alter table public.api_call_logs
    add column if not exists provider_call_id uuid references public.gremlin_provider_call_windows(id) on delete set null,
    add column if not exists reason text,
    add column if not exists window_start timestamptz,
    add column if not exists requested_fields text[] not null default '{}'::text[];

create unique index if not exists api_call_logs_provider_call_uidx
    on public.api_call_logs(provider_call_id)
    where provider_call_id is not null;

create or replace function public.gremlin_claim_provider_call(
    p_provider text,
    p_operation text,
    p_reason text,
    p_place_id text default null,
    p_area_key text default null,
    p_window_start timestamptz default now(),
    p_requested_fields text[] default '{}'::text[]
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    policy public.gremlin_provider_policies%rowtype;
    normalized_window timestamptz;
    normalized_scope text := coalesce(nullif(trim(p_place_id), ''), nullif(trim(p_area_key), ''), 'global');
    today_fortaleza date := (timezone('America/Fortaleza', now()))::date;
    used_calls integer;
    existing_call public.gremlin_provider_call_windows%rowtype;
    created_call public.gremlin_provider_call_windows%rowtype;
begin
    if char_length(trim(coalesce(p_reason, ''))) < 3 then
        raise exception 'provider_call_reason_required';
    end if;

    select * into policy
    from public.gremlin_provider_policies
    where provider = p_provider and operation = p_operation;
    if not found then raise exception 'provider_policy_not_found'; end if;

    normalized_window := to_timestamp(
        floor(extract(epoch from coalesce(p_window_start, now())) / (policy.window_minutes * 60))
        * (policy.window_minutes * 60)
    );

    perform pg_advisory_xact_lock(hashtext(p_provider || ':' || p_operation || ':' || today_fortaleza::text));

    select * into existing_call
    from public.gremlin_provider_call_windows
    where provider = p_provider
      and operation = p_operation
      and scope_key = normalized_scope
      and window_start = normalized_window;
    if found then
        return jsonb_build_object(
            'allowed', false,
            'reason', 'duplicate_window',
            'call_id', existing_call.id,
            'status', existing_call.status,
            'window_end', existing_call.window_end
        );
    end if;

    insert into public.gremlin_provider_daily_usage (usage_date, provider, operation)
    values (today_fortaleza, p_provider, p_operation)
    on conflict (usage_date, provider, operation) do nothing;

    select calls into used_calls
    from public.gremlin_provider_daily_usage
    where usage_date = today_fortaleza and provider = p_provider and operation = p_operation
    for update;

    if not policy.enabled or used_calls >= policy.daily_call_limit then
        insert into public.gremlin_provider_call_windows (
            provider, operation, place_id, area_key, window_start, window_end,
            reason, requested_fields, status, skip_reason, completed_at
        ) values (
            p_provider, p_operation, nullif(trim(p_place_id), ''), nullif(trim(p_area_key), ''),
            normalized_window, normalized_window + make_interval(mins => policy.window_minutes),
            trim(p_reason), coalesce(p_requested_fields, '{}'::text[]), 'skipped',
            case when not policy.enabled then 'provider_disabled' else 'daily_limit_reached' end,
            now()
        ) returning * into created_call;

        update public.gremlin_provider_daily_usage
        set skipped = skipped + 1, updated_at = now()
        where usage_date = today_fortaleza and provider = p_provider and operation = p_operation;

        return jsonb_build_object(
            'allowed', false,
            'reason', created_call.skip_reason,
            'call_id', created_call.id,
            'window_end', created_call.window_end,
            'daily_limit', policy.daily_call_limit,
            'calls_used', used_calls
        );
    end if;

    insert into public.gremlin_provider_call_windows (
        provider, operation, place_id, area_key, window_start, window_end,
        reason, requested_fields, status
    ) values (
        p_provider, p_operation, nullif(trim(p_place_id), ''), nullif(trim(p_area_key), ''),
        normalized_window, normalized_window + make_interval(mins => policy.window_minutes),
        trim(p_reason), coalesce(p_requested_fields, '{}'::text[]), 'claimed'
    ) returning * into created_call;

    update public.gremlin_provider_daily_usage
    set calls = calls + 1, updated_at = now()
    where usage_date = today_fortaleza and provider = p_provider and operation = p_operation;

    return jsonb_build_object(
        'allowed', true,
        'reason', 'claimed',
        'call_id', created_call.id,
        'window_start', created_call.window_start,
        'window_end', created_call.window_end,
        'daily_limit', policy.daily_call_limit,
        'calls_used', used_calls + 1
    );
end;
$$;

create or replace function public.gremlin_finish_provider_call(
    p_call_id uuid,
    p_status text,
    p_http_status integer default null,
    p_duration_ms integer default null,
    p_error_message text default null
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    finished public.gremlin_provider_call_windows%rowtype;
    today_fortaleza date;
begin
    if p_status not in ('success', 'empty', 'error') then
        raise exception 'invalid_provider_call_status';
    end if;

    update public.gremlin_provider_call_windows
    set status = p_status,
        http_status = p_http_status,
        duration_ms = greatest(0, p_duration_ms),
        error_message = left(p_error_message, 500),
        completed_at = now()
    where id = p_call_id and status = 'claimed'
    returning * into finished;
    if not found then return false; end if;

    today_fortaleza := (timezone('America/Fortaleza', finished.created_at))::date;
    update public.gremlin_provider_daily_usage
    set successes = successes + case when p_status = 'success' then 1 else 0 end,
        empty_results = empty_results + case when p_status = 'empty' then 1 else 0 end,
        errors = errors + case when p_status = 'error' then 1 else 0 end,
        updated_at = now()
    where usage_date = today_fortaleza
      and provider = finished.provider and operation = finished.operation;

    insert into public.api_call_logs (
        provider, operation, status, http_status, duration_ms,
        place_id, area_key, error_message, provider_call_id,
        reason, window_start, requested_fields
    ) values (
        case finished.provider when 'google_places' then 'google_places' else finished.provider end,
        finished.operation, p_status, p_http_status, greatest(0, p_duration_ms),
        finished.place_id, finished.area_key, left(p_error_message, 500), finished.id,
        finished.reason, finished.window_start, finished.requested_fields
    );

    return true;
end;
$$;

revoke all on function public.gremlin_claim_provider_call(text, text, text, text, text, timestamptz, text[]) from public, anon, authenticated;
revoke all on function public.gremlin_finish_provider_call(uuid, text, integer, integer, text) from public, anon, authenticated;
grant execute on function public.gremlin_claim_provider_call(text, text, text, text, text, timestamptz, text[]) to service_role;
grant execute on function public.gremlin_finish_provider_call(uuid, text, integer, integer, text) to service_role;
