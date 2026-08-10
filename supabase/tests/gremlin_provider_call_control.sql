-- Provider idempotency, budget and scheduler selection regressions.
-- All synthetic claims are rolled back and never reach a provider.

begin;

do $test$
declare
    first_claim jsonb;
    duplicate_claim jsonb;
    call_id uuid;
begin
    first_claim := public.gremlin_claim_provider_call(
        'outscraper', 'live_place', 'automated_regression',
        (select place_id from public.places order by place_id limit 1),
        null, '2099-01-01 12:05:00+00',
        array['place_id', 'popular_times']
    );
    if not coalesce((first_claim->>'allowed')::boolean, false) then
        raise exception 'first provider call was not claimed';
    end if;
    duplicate_claim := public.gremlin_claim_provider_call(
        'outscraper', 'live_place', 'automated_regression_duplicate',
        (select place_id from public.places order by place_id limit 1),
        null, '2099-01-01 12:55:00+00',
        array['place_id']
    );
    if coalesce((duplicate_claim->>'allowed')::boolean, false)
       or duplicate_claim->>'reason' <> 'duplicate_window' then
        raise exception 'same provider/place/hour was not deduplicated';
    end if;

    call_id := (first_claim->>'call_id')::uuid;
    if not public.gremlin_finish_provider_call(call_id, 'empty', 200, 25, null) then
        raise exception 'claimed provider call was not finished';
    end if;
    if public.gremlin_finish_provider_call(call_id, 'success', 200, 25, null) then
        raise exception 'provider call was finished twice';
    end if;

    if exists (
        select 1 from public.gremlin_places_due_for_live(100) due
        join public.places place on place.place_id = due.place_id
        left join public.place_live_movement movement on movement.place_id = due.place_id
        join public.gremlin_place_catalog catalog on catalog.place_id = due.place_id
        where catalog.state <> 'approved'
           or catalog.valid_media_count < 1
           or place.business_status <> 'OPERATIONAL'
           or coalesce(movement.outscraper_disabled, false)
           or not coalesce((place.current_opening_hours->>'openNow')::boolean, place.open_now, false)
    ) then
        raise exception 'hourly job selected a closed or ineligible place';
    end if;
end
$test$;

rollback;
