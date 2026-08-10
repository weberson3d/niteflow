-- Movement labels, source attribution and three-empty weekly fallback.
-- Uses an existing place and rolls every mutation back.

begin;

do $test$
declare
    target_place text;
    local_now timestamp := timezone('America/Fortaleza', now());
    day_number integer := extract(isodow from local_now)::integer;
    hour_number integer := extract(hour from local_now)::integer;
    historical_payload jsonb;
    pulse record;
    probe record;
    first_at timestamptz := now() - interval '2 hours';
begin
    select catalog.place_id into target_place
    from public.gremlin_place_catalog catalog
    where catalog.state = 'approved'
    order by catalog.place_id
    limit 1;
    if target_place is null then raise exception 'no approved place available for movement regression'; end if;

    historical_payload := jsonb_build_object(
        'place_id', target_place,
        'time_zone', 'America/Fortaleza',
        'popular_times', jsonb_build_array(jsonb_build_object(
            'day', day_number,
            'popular_times', jsonb_build_array(jsonb_build_object(
                'hour', hour_number,
                'percentage', 65
            ))
        ))
    );

    update public.place_live_movement
       set no_live_attempts = 0, stage_misses = 0, probe_stage = 'discovery',
           next_attempt_at = first_at, outscraper_disabled = false
     where place_id = target_place;

    perform * from public.gremlin_record_movement_probe(target_place, true, 82, historical_payload, now());
    select * into pulse from public.gremlin_pulse_snapshot(target_place);
    if pulse.signal_type <> 'live'
       or pulse.movement_label <> 'Ao vivo — muito movimentado'
       or pulse.source_label not like 'Outscraper%'
       or pulse.confidence <> 'alta'
       or pulse.updated_at is null then
        raise exception 'recent live movement was not labeled or attributed correctly';
    end if;

    update public.place_live_movement
       set no_live_attempts = 0, stage_misses = 0, probe_stage = 'discovery',
           next_attempt_at = first_at
     where place_id = target_place;
    perform * from public.gremlin_record_movement_probe(target_place, false, null, historical_payload, first_at);
    perform * from public.gremlin_record_movement_probe(target_place, false, null, historical_payload, first_at + interval '1 hour');
    select * into probe from public.gremlin_record_movement_probe(
        target_place, false, null, historical_payload, first_at + interval '2 hours'
    );
    if probe.consecutive_misses <> 3
       or probe.probe_stage <> 'weekly_once'
       or probe.next_attempt_at < first_at + interval '7 days 1 hour 59 minutes' then
        raise exception 'three empty live probes did not suspend hourly checks for one week';
    end if;

    select * into pulse from public.gremlin_pulse_snapshot(target_place);
    if pulse.signal_type <> 'estimated'
       or pulse.movement_label <> 'Estimado para este horário'
       or pulse.source_label not like 'Movimento habitual%'
       or pulse.estimated_percent <> 65
       or pulse.updated_at is null then
        raise exception 'historical movement was not identified as an estimate';
    end if;
end
$test$;

rollback;
