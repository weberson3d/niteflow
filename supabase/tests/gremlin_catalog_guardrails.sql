-- Read-only regression checks for the Gremlin catalog RPC.
-- Run with a role that may execute the service-only catalog functions.

do $test$
declare
    reference_lat constant double precision := -6.0634646;
    reference_lng constant double precision := -49.9154622;
begin
    if exists (
        select 1
        from public.gremlin_catalog_candidates(reference_lat, reference_lng, 5, '') candidate
        where candidate.distance_km > 5.000001
    ) then
        raise exception '5 km filter returned an out-of-radius place';
    end if;

    if exists (
        select 1
        from public.gremlin_catalog_candidates(reference_lat, reference_lng, 15, '') candidate
        where not public.gremlin_place_is_eligible(candidate.place->>'place_id')
    ) then
        raise exception 'catalog returned an ineligible place';
    end if;

    if exists (
        select 1
        from public.gremlin_catalog_candidates(reference_lat, reference_lng, 15, '') candidate
        where coalesce(candidate.place->>'cover_photo_url', '') = ''
           or public.gremlin_fold_text(candidate.place->>'name') ~
              '(^|[^a-z0-9])(distribuidora|conveniencia|supermercado|atacadista|mercantil)([^a-z0-9]|$)'
    ) then
        raise exception 'catalog media/category guard failed';
    end if;

    if exists (
        select 1
        from (
            select public.gremlin_normalize_place_name(candidate.place->>'name') as name_key,
                   round((candidate.place->>'latitude')::numeric, 3) as latitude_key,
                   round((candidate.place->>'longitude')::numeric, 3) as longitude_key,
                   count(*) as amount
            from public.gremlin_catalog_candidates(reference_lat, reference_lng, 15, '') candidate
            group by 1, 2, 3
        ) duplicates
        where duplicates.amount > 1
    ) then
        raise exception 'catalog returned duplicate places';
    end if;
end
$test$;
