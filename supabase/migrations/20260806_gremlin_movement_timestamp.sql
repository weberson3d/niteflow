-- Historical estimates use the provider fetch time as their visible update time.

create or replace function public.gremlin_pulse_snapshot(p_place_id text)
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

revoke all on function public.gremlin_pulse_snapshot(text) from public, anon, authenticated;
grant execute on function public.gremlin_pulse_snapshot(text) to service_role;
