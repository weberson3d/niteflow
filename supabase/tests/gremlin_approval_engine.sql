-- Approval/media regressions. All evaluation timestamps are rolled back.

begin;

select * from public.gremlin_refresh_catalog_approval();

do $test$
begin
    if (select count(*) from public.gremlin_place_catalog) <>
       (select count(*) from public.places) then
        raise exception 'not every place has a catalog state';
    end if;

    if exists (
        select 1
        from public.gremlin_place_catalog catalog
        join public.places place on place.place_id = catalog.place_id
        where catalog.state = 'approved'
          and (
              catalog.valid_media_count = 0
              or catalog.quality_score < catalog.quality_threshold
              or place.business_status <> 'OPERATIONAL'
              or not public.gremlin_is_allowed_place_type(place.primary_type)
              or public.gremlin_is_blocked_place_name(place.name)
              or catalog.duplicate_of is not null
              or catalog.open_fraud_reports > 0
          )
    ) then
        raise exception 'an approved place violates an eliminatory rule';
    end if;

    if not public.gremlin_is_allowed_place_type('art_museum')
       or not public.gremlin_is_allowed_place_type('fast_food_restaurant')
       or not public.gremlin_is_allowed_place_type('brazilian_restaurant')
       or not public.gremlin_is_allowed_place_type('philharmonic_hall')
       or not public.gremlin_is_allowed_place_type('city_park')
       or not public.gremlin_is_allowed_place_type('convention_center')
       or not public.gremlin_is_allowed_place_type('bakery') then
        raise exception 'valid leisure subcategories are being rejected';
    end if;

    if public.gremlin_is_allowed_place_type('convenience_store')
       or public.gremlin_is_allowed_place_type('gas_station')
       or public.gremlin_is_allowed_place_type('supermarket')
       or public.gremlin_is_allowed_place_type('wholesaler')
       or public.gremlin_is_allowed_place_type('delivery_service') then
        raise exception 'blocked commerce/service categories are being accepted';
    end if;

    if exists (
        select 1
        from public.gremlin_place_catalog catalog
        where catalog.state_reason in ('quality_threshold_met', 'quality_below_adaptive_threshold')
          and ((catalog.state = 'approved') is distinct from
               (catalog.quality_score >= catalog.quality_threshold))
    ) then
        raise exception 'approval uses a fixed cap instead of the adaptive quality threshold';
    end if;

    if (select count(distinct candidate_count_city) from public.gremlin_place_catalog) < 2
       or (select count(distinct quality_threshold) from public.gremlin_place_catalog) < 2 then
        raise exception 'city-size/category adaptation is not active';
    end if;

    if exists (
        select 1
        from public.gremlin_place_media_assets media
        join public.gremlin_place_catalog catalog on catalog.place_id = media.place_id
        where media.validation_state in ('invalid', 'broken')
          and catalog.state = 'approved'
          and not exists (
              select 1 from public.gremlin_place_media_assets replacement
              where replacement.place_id = media.place_id
                and replacement.validation_state = 'valid'
          )
    ) then
        raise exception 'place with no valid replacement media is visible';
    end if;

    if exists (
        select 1
        from public.gremlin_catalog_candidates(-6.0634646, -49.9154622, 5, '') candidate
        where candidate.distance_km > 5.000001
           or not public.gremlin_place_is_eligible(candidate.place->>'place_id')
           or coalesce(candidate.place->>'media_asset_id', '') = ''
           or coalesce(candidate.place->>'cover_photo_url', '') = ''
    ) then
        raise exception 'approved catalog RPC leaked an invalid result';
    end if;
end
$test$;

rollback;
