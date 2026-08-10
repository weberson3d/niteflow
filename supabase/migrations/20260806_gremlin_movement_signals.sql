-- Unified movement signal: recent Outscraper live data, habitual Popular Times
-- and recent community reports. Missing data remains unlabeled on cards.

create or replace function public.gremlin_historical_percent_from_payload(
    p_payload jsonb,
    p_at timestamptz default now()
)
returns integer
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    zone_name text := nullif(trim(p_payload->>'time_zone'), '');
    local_time timestamp;
    iso_day integer;
    target_hour integer;
    day_item jsonb;
    slot_item jsonb;
    day_value text;
    slot_hour integer;
    slot_percent integer;
begin
    if p_payload is null or jsonb_typeof(p_payload->'popular_times') is distinct from 'array' then
        return null;
    end if;
    begin
        local_time := timezone(coalesce(zone_name, 'America/Fortaleza'), p_at);
    exception when invalid_parameter_value then
        local_time := timezone('America/Fortaleza', p_at);
    end;
    iso_day := extract(isodow from local_time)::integer;
    target_hour := extract(hour from local_time)::integer;

    for day_item in select value from jsonb_array_elements(coalesce(p_payload->'popular_times', '[]'::jsonb))
    loop
        day_value := public.gremlin_fold_text(day_item->>'day');
        if not (
            (day_value ~ '^[0-9]+$' and (
                day_value::integer = iso_day
                or (day_value::integer = 0 and iso_day = 7)
            ))
            or day_value = case iso_day
                when 1 then 'monday' when 2 then 'tuesday' when 3 then 'wednesday'
                when 4 then 'thursday' when 5 then 'friday' when 6 then 'saturday'
                when 7 then 'sunday' end
            or day_value = case iso_day
                when 1 then 'segunda' when 2 then 'terca' when 3 then 'quarta'
                when 4 then 'quinta' when 5 then 'sexta' when 6 then 'sabado'
                when 7 then 'domingo' end
            or day_value = case iso_day
                when 1 then 'segunda-feira' when 2 then 'terca-feira' when 3 then 'quarta-feira'
                when 4 then 'quinta-feira' when 5 then 'sexta-feira' when 6 then 'sabado'
                when 7 then 'domingo' end
        ) then continue; end if;

        if jsonb_typeof(day_item->'popular_times') is distinct from 'array' then continue; end if;
        for slot_item in select value from jsonb_array_elements(day_item->'popular_times')
        loop
            if coalesce(slot_item->>'hour', '') !~ '^[0-9]{1,2}$'
               or coalesce(slot_item->>'percentage', '') !~ '^[0-9]{1,3}$' then
                continue;
            end if;
            slot_hour := (slot_item->>'hour')::integer;
            slot_percent := (slot_item->>'percentage')::integer;
            if slot_hour = target_hour and slot_percent between 0 and 100 then
                return slot_percent;
            end if;
        end loop;
    end loop;
    return null;
end;
$$;

create or replace function public.gremlin_record_movement_probe(
    p_place_id text,
    p_has_live boolean,
    p_live_percent integer,
    p_payload jsonb,
    p_at timestamptz default now()
)
returns table(
    consecutive_misses integer,
    probe_stage text,
    next_attempt_at timestamptz,
    valid_until timestamptz,
    historical_percent integer
)
language plpgsql
security definer
set search_path = ''
as $$
declare
    existing public.place_live_movement%rowtype;
    misses integer;
    next_hour timestamptz := date_trunc('hour', p_at) + interval '1 hour';
    next_probe timestamptz;
    next_stage text;
    historical integer := public.gremlin_historical_percent_from_payload(p_payload, p_at);
begin
    if p_place_id is null or not exists (select 1 from public.places where place_id = p_place_id) then
        raise exception 'invalid_movement_place';
    end if;
    if coalesce(p_has_live, false) and (p_live_percent is null or p_live_percent not between 0 and 100) then
        raise exception 'invalid_live_percent';
    end if;

    select * into existing
    from public.place_live_movement
    where place_id = p_place_id
    for update;

    misses := case when coalesce(p_has_live, false) then 0
        else greatest(coalesce(existing.no_live_attempts, 0), coalesce(existing.stage_misses, 0)) + 1 end;
    next_stage := case
        when coalesce(p_has_live, false) then 'trusted'
        when misses >= 3 then 'weekly_once'
        else 'discovery'
    end;
    next_probe := case when not coalesce(p_has_live, false) and misses >= 3
        then p_at + interval '7 days' else next_hour end;

    insert into public.place_live_movement (
        place_id, live_percent, live_payload, has_live_data, is_live_open,
        fetched_at, valid_until, next_attempt_at, no_live_until, wait_for_reopen,
        no_live_attempts, last_error, updated_at, last_live_at, ever_had_live,
        total_probe_attempts, total_live_checks, probe_stage, stage_misses,
        stage_started_at, last_historical_percent, last_probe_had_historical_movement
    ) values (
        p_place_id,
        case when coalesce(p_has_live, false) then p_live_percent else null end,
        coalesce(p_payload, '{}'::jsonb),
        coalesce(p_has_live, false),
        case when coalesce(p_has_live, false) then true else null end,
        p_at,
        case when coalesce(p_has_live, false) then next_hour else null end,
        next_probe,
        null,
        false,
        misses,
        null,
        p_at,
        case when coalesce(p_has_live, false) then p_at else existing.last_live_at end,
        coalesce(existing.ever_had_live, false) or coalesce(p_has_live, false),
        coalesce(existing.total_probe_attempts, 0) + 1,
        coalesce(existing.total_live_checks, 0) + case when coalesce(p_has_live, false) then 1 else 0 end,
        next_stage,
        misses,
        case when coalesce(p_has_live, false) or misses = 1 then p_at else coalesce(existing.stage_started_at, p_at) end,
        historical,
        historical is not null and historical > 0
    )
    on conflict (place_id) do update set
        live_percent = excluded.live_percent,
        live_payload = excluded.live_payload,
        has_live_data = excluded.has_live_data,
        is_live_open = excluded.is_live_open,
        fetched_at = excluded.fetched_at,
        valid_until = excluded.valid_until,
        next_attempt_at = excluded.next_attempt_at,
        no_live_until = null,
        wait_for_reopen = false,
        no_live_attempts = excluded.no_live_attempts,
        last_error = null,
        updated_at = excluded.updated_at,
        last_live_at = excluded.last_live_at,
        ever_had_live = excluded.ever_had_live,
        total_probe_attempts = excluded.total_probe_attempts,
        total_live_checks = excluded.total_live_checks,
        probe_stage = excluded.probe_stage,
        stage_misses = excluded.stage_misses,
        stage_started_at = excluded.stage_started_at,
        last_historical_percent = excluded.last_historical_percent,
        last_probe_had_historical_movement = excluded.last_probe_had_historical_movement;

    return query select misses, next_stage, next_probe,
        case when coalesce(p_has_live, false) then next_hour else null end,
        historical;
end;
$$;

drop function if exists public.gremlin_pulse_snapshot(text);
create function public.gremlin_pulse_snapshot(p_place_id text)
returns table (
    movement_level integer,
    movement_label text,
    signal_type text,
    source_label text,
    confidence text,
    updated_at timestamptz,
    evidence_count integer,
    live_percent integer,
    estimated_percent integer
)
language sql
stable
security definer
set search_path = ''
as $$
with movement as (
    select row.*,
           public.gremlin_historical_percent_from_payload(row.live_payload, now()) as habitual_percent
    from public.place_live_movement row
    where row.place_id = p_place_id
), community as (
    select avg(report.movement_level)::numeric as average_level,
           count(*)::integer as report_count,
           count(distinct report.user_id)::integer as distinct_people,
           max(report.reported_at) as last_report
    from public.gremlin_pulse_reports report
    where report.place_id = p_place_id
      and report.reported_at >= now() - interval '3 hours'
), signals as (
    select
        case when movement.has_live_data
               and movement.live_percent between 0 and 100
               and movement.fetched_at >= now() - interval '70 minutes'
               and movement.valid_until > now()
             then movement.live_percent end as recent_live_percent,
        movement.habitual_percent,
        movement.fetched_at,
        community.average_level,
        community.report_count,
        community.distinct_people,
        community.last_report
    from community
    left join movement on true
), levels as (
    select signals.*,
        case
            when recent_live_percent is null then null
            when recent_live_percent < 30 then 1
            when recent_live_percent < 55 then 2
            when recent_live_percent < 80 then 3
            else 4
        end as live_level,
        case
            when habitual_percent is null then null
            when habitual_percent < 30 then 1
            when habitual_percent < 55 then 2
            when habitual_percent < 80 then 3
            else 4
        end as habitual_level
    from signals
), combined as (
    select levels.*,
        case
            when live_level is not null and average_level is not null
                then round(live_level * 0.70 + average_level * 0.30)::integer
            when live_level is not null then live_level
            when habitual_level is not null and average_level is not null
                then round(habitual_level * 0.60 + average_level * 0.40)::integer
            when habitual_level is not null then habitual_level
            when average_level is not null then round(average_level)::integer
            else null
        end as final_level
    from levels
)
select
    combined.final_level,
    case
        when combined.live_level is not null then case combined.final_level
            when 1 then 'Ao vivo — tranquilo agora'
            when 2 then 'Ao vivo — movimento moderado'
            when 3 then 'Ao vivo — movimentado'
            when 4 then 'Ao vivo — muito movimentado'
        end
        when combined.final_level is not null then 'Estimado para este horário'
        else ''
    end,
    case
        when combined.live_level is not null then 'live'
        when combined.habitual_level is not null then 'estimated'
        when combined.average_level is not null then 'community'
        else 'insufficient'
    end,
    case
        when combined.live_level is not null and combined.average_level is not null then 'Outscraper + comunidade'
        when combined.live_level is not null then 'Outscraper'
        when combined.habitual_level is not null and combined.average_level is not null then 'Movimento habitual + comunidade'
        when combined.habitual_level is not null then 'Movimento habitual'
        when combined.average_level is not null then 'Relato da comunidade'
        else null
    end,
    case
        when combined.live_level is not null then 'alta'
        when combined.distinct_people >= 3 then 'alta'
        when combined.habitual_level is not null or combined.distinct_people >= 2 then 'média'
        else 'baixa'
    end,
    greatest(
        case when combined.live_level is not null or combined.habitual_level is not null then combined.fetched_at end,
        combined.last_report
    ),
    coalesce(combined.report_count, 0) + case when combined.live_level is not null then 1 else 0 end
        + case when combined.habitual_level is not null then 1 else 0 end,
    combined.recent_live_percent,
    combined.habitual_percent
from combined;
$$;

create or replace function public.gremlin_pulse_snapshots(p_place_ids text[])
returns table (
    place_id text,
    movement_level integer,
    movement_label text,
    signal_type text,
    source_label text,
    confidence text,
    updated_at timestamptz,
    evidence_count integer,
    live_percent integer,
    estimated_percent integer
)
language sql
stable
security definer
set search_path = ''
as $$
    select requested.place_id, pulse.*
    from unnest(coalesce(p_place_ids, '{}'::text[])) requested(place_id)
    cross join lateral public.gremlin_pulse_snapshot(requested.place_id) pulse;
$$;

revoke all on function public.gremlin_historical_percent_from_payload(jsonb, timestamptz) from public, anon, authenticated;
revoke all on function public.gremlin_record_movement_probe(text, boolean, integer, jsonb, timestamptz) from public, anon, authenticated;
revoke all on function public.gremlin_pulse_snapshot(text) from public, anon, authenticated;
revoke all on function public.gremlin_pulse_snapshots(text[]) from public, anon, authenticated;
grant execute on function public.gremlin_historical_percent_from_payload(jsonb, timestamptz) to service_role;
grant execute on function public.gremlin_record_movement_probe(text, boolean, integer, jsonb, timestamptz) to service_role;
grant execute on function public.gremlin_pulse_snapshot(text) to service_role;
grant execute on function public.gremlin_pulse_snapshots(text[]) to service_role;
