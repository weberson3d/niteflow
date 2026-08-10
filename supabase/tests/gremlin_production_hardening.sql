-- Deterministic production-hardening invariants. Every mutation is rolled back.
begin;

do $test$
declare
    rate jsonb;
    second_rate jsonb;
    target_user text;
    target_asset uuid;
    original_state text;
    state_after_queue text;
    queued_state text;
    report_result jsonb;
    duplicate_report jsonb;
    target_place text;
    manual_visit uuid;
    pulse_state text;
    duplicate_failed boolean := false;
begin
    select user_id into target_user from public.social_profiles order by user_id limit 1;
    select id, validation_state into target_asset, original_state
    from public.gremlin_place_media_assets order by id limit 1;
    select place_id into target_place from public.places order by place_id limit 1;
    if target_user is null or target_asset is null or target_place is null then
        raise exception 'production_hardening_test_requires_seed_data';
    end if;

    rate := public.gremlin_consume_api_rate_limit(target_user, 'hardening_test', 1, 60, 1, '2099-01-01 00:00:00+00');
    second_rate := public.gremlin_consume_api_rate_limit(target_user, 'hardening_test', 1, 60, 1, '2099-01-01 00:00:01+00');
    if not (rate->>'allowed')::boolean or (second_rate->>'allowed')::boolean
       or (second_rate->>'count')::integer <> 1 then
        raise exception 'bounded API bucket did not reject over-limit request';
    end if;

    begin
        perform public.gremlin_consume_api_rate_limit(target_user, 'hardening_test', 1001, 60, 1, now());
    exception when others then
        duplicate_failed := true;
    end;
    if not duplicate_failed then raise exception 'unbounded rate limit was accepted'; end if;

    if public.gremlin_mark_media_failure(target_asset, 404) then
        raise exception 'compatibility media failure directly hid an asset';
    end if;
    select validation_state, server_verification_state into state_after_queue, queued_state
    from public.gremlin_place_media_assets where id = target_asset;
    if state_after_queue is distinct from original_state then
        raise exception 'client media report changed asset validation state';
    end if;
    if queued_state <> 'pending' then raise exception 'media failure was not queued for verification'; end if;

    report_result := public.gremlin_report_media_failure(
        target_user, 'hardening-media-report-1', target_asset, 404, 'not_found'
    );
    duplicate_report := public.gremlin_report_media_failure(
        target_user, 'hardening-media-report-2', target_asset, 404, 'not_found'
    );
    if (report_result->>'distinct_reports')::integer <> 1
       or (duplicate_report->>'distinct_reports')::integer <> 1 then
        raise exception 'one reporter was counted as multiple media failures';
    end if;
    duplicate_failed := false;
    begin
        perform public.gremlin_verify_media_failure(target_asset, true, 404, 'transactional test');
    exception when others then
        duplicate_failed := true;
    end;
    if not duplicate_failed then
        raise exception 'server verifier broke media without three distinct reports';
    end if;

    insert into public.gremlin_visits (
        user_id, place_id, confirmation_method, movement_level, visibility
    ) values (target_user, target_place, 'user', 4, 'private')
    returning id into manual_visit;
    insert into public.gremlin_pulse_reports(user_id, place_id, visit_id, movement_level)
    values (target_user, target_place, manual_visit, 4)
    returning verification_state into pulse_state;
    if pulse_state <> 'unverified' then
        raise exception 'manual visit contributed verified movement';
    end if;

    if public.gremlin_small_city_top_n(0) <> 0
       or public.gremlin_small_city_top_n(1) <> 1
       or public.gremlin_small_city_top_n(9) <> 3
       or public.gremlin_small_city_top_n(16) <> 4 then
        raise exception 'small-city top-N is not deterministic and adaptive';
    end if;

    if exists (
        select 1 from public.gremlin_place_catalog catalog
        join public.places place on place.place_id = catalog.place_id
        where public.gremlin_place_is_eligible(catalog.place_id)
          and (
              coalesce(nullif(trim(place.formatted_address), ''), nullif(trim(place.short_formatted_address), ''), nullif(trim(place.vicinity), '')) is null
              or public.gremlin_actual_valid_media_count(place.place_id) = 0
              or not exists (
                  select 1 from public.gremlin_source_records source
                  where source.entity_kind = 'place' and source.entity_id = place.place_id
                    and source.provider = 'google_places' and source.data_kind = 'catalog'
                    and source.query_status = 'success' and source.expires_at > now()
              )
          )
    ) then
        raise exception 'eligibility leaked missing address, current source, or storage object';
    end if;

    if exists (
        select 1 from public.gremlin_place_catalog catalog
        where catalog.valid_media_count <> public.gremlin_actual_valid_media_count(catalog.place_id)
    ) then
        raise exception 'catalog media count is not joined to current storage objects';
    end if;

    if exists (
        select 1 from public.gremlin_current_city_feed_items('__hardening_missing_city__', 101)
    ) then
        raise exception 'bounded current feed returned a nonexistent city';
    end if;

    if has_function_privilege('anon', 'public.get_edge_secret(text)', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.get_edge_secret(text)', 'EXECUTE')
       or has_function_privilege('anon', 'public.gremlin_verify_media_failure(uuid,boolean,integer,text)', 'EXECUTE')
       or has_table_privilege('authenticated', 'public.gremlin_upload_reservations', 'SELECT') then
        raise exception 'privileged hardening API leaked to a client role';
    end if;

    if not exists (
        select 1 from public.gremlin_provider_policies
        where provider = 'google_places' and operation = 'photo_media'
          and enabled and daily_call_limit > 0
    ) then
        raise exception 'Google photo media provider policy is missing';
    end if;
end
$test$;

do $test$
declare
    target_user text;
    target_place text;
    first_id uuid;
    conflict_seen boolean := false;
begin
    select user_id into target_user from public.social_profiles order by user_id limit 1;
    select place_id into target_place from public.places order by place_id limit 1;
    insert into public.gremlin_recommendation_signals(user_id, place_id, signal_type, event_id)
    values (target_user, target_place, 'view', 'hardening-idempotency-event')
    returning id into first_id;
    begin
        insert into public.gremlin_recommendation_signals(user_id, place_id, signal_type, event_id)
        values (target_user, target_place, 'view', 'hardening-idempotency-event');
    exception when unique_violation then
        conflict_seen := true;
    end;
    if not conflict_seen then raise exception 'recommendation event_id was not idempotent'; end if;
end
$test$;

rollback;
