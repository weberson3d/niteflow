-- Runtime media guard: a missing object is hidden immediately and another
-- validated asset is selected when available.

create or replace function public.gremlin_place_passes_guardrails(candidate public.places)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from public.gremlin_place_catalog catalog
        where catalog.place_id = candidate.place_id
          and catalog.state = 'approved'
          and public.gremlin_is_allowed_place_type(candidate.primary_type)
          and not public.gremlin_is_blocked_place_name(candidate.name)
          and candidate.business_status = 'OPERATIONAL'
          and candidate.latitude between -90 and 90
          and candidate.longitude between -180 and 180
          and exists (
              select 1
              from public.gremlin_place_media_assets media
              join storage.objects object
                on object.bucket_id = media.storage_bucket
               and object.name = media.storage_path
              where media.place_id = candidate.place_id
                and media.validation_state = 'valid'
                and coalesce(media.public_url, '') <> ''
                and coalesce(object.metadata->>'mimetype', '') like 'image/%'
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
        select
            p_lat as latitude,
            p_lng as longitude,
            greatest(0.5::double precision, least(coalesce(p_radius_km, 15), 250)) as radius_km,
            public.gremlin_fold_text(trim(coalesce(p_query, ''))) as query
        where p_lat is not null
          and p_lng is not null
          and p_lat between -90 and 90
          and p_lng between -180 and 180
          and p_lat not in ('Infinity'::float8, '-Infinity'::float8)
          and p_lng not in ('Infinity'::float8, '-Infinity'::float8)
    ),
    guarded as (
        select
            candidate.*,
            selected_media.id as selected_media_asset_id,
            selected_media.public_url as selected_media_url,
            6371.0088 * 2 * asin(least(1::double precision, sqrt(
                power(sin(radians(candidate.latitude - parameters.latitude) / 2), 2) +
                cos(radians(parameters.latitude)) * cos(radians(candidate.latitude)) *
                power(sin(radians(candidate.longitude - parameters.longitude) / 2), 2)
            ))) as calculated_distance_km
        from public.places candidate
        cross join parameters
        cross join lateral (
            select media.id, media.public_url
            from public.gremlin_place_media_assets media
            join storage.objects object
              on object.bucket_id = media.storage_bucket
             and object.name = media.storage_path
            where media.place_id = candidate.place_id
              and media.validation_state = 'valid'
              and coalesce(media.public_url, '') <> ''
              and coalesce(object.metadata->>'mimetype', '') like 'image/%'
            order by
                media.is_primary desc,
                case media.media_role
                    when 'environment' then 1
                    when 'interior' then 2
                    when 'food_drink_attraction' then 3
                    when 'facade' then 4
                    when 'verified_visit' then 5
                    else 6
                end,
                media.validated_at desc nulls last,
                media.id
            limit 1
        ) selected_media
        where public.gremlin_place_passes_guardrails(candidate)
          and (
              parameters.query = ''
              or public.gremlin_fold_text(candidate.name) like '%' || parameters.query || '%'
              or public.gremlin_fold_text(candidate.primary_type_display_name) like '%' || parameters.query || '%'
              or public.gremlin_fold_text(candidate.primary_type) like '%' || parameters.query || '%'
              or public.gremlin_fold_text(coalesce(candidate.short_formatted_address, candidate.formatted_address, candidate.vicinity))
                    like '%' || parameters.query || '%'
          )
    ),
    inside_radius as (
        select guarded.*
        from guarded
        cross join parameters
        where guarded.calculated_distance_km <= parameters.radius_km
    ),
    deduplicated as (
        select inside_radius.*,
               row_number() over (
                   partition by public.gremlin_normalize_place_name(inside_radius.name),
                                round(inside_radius.latitude::numeric, 3),
                                round(inside_radius.longitude::numeric, 3)
                   order by coalesce(inside_radius.user_ratings_total, 0) desc,
                            coalesce(inside_radius.rating, 0) desc,
                            inside_radius.place_id desc
               ) as duplicate_rank
        from inside_radius
    )
    select
        (
            to_jsonb(deduplicated)
            - 'id' - 'raw_json' - 'duplicate_rank' - 'calculated_distance_km'
            - 'selected_media_asset_id' - 'selected_media_url'
        ) || jsonb_build_object(
            'media_asset_id', deduplicated.selected_media_asset_id,
            'cover_photo_url', deduplicated.selected_media_url
        ) as place,
        round(deduplicated.calculated_distance_km::numeric, 3)::double precision as distance_km
    from deduplicated
    where deduplicated.duplicate_rank = 1
    order by deduplicated.calculated_distance_km,
             coalesce(deduplicated.user_ratings_total, 0) desc,
             coalesce(deduplicated.rating, 0) desc;
$$;

create or replace function public.gremlin_mark_media_failure(
    p_media_asset_id uuid,
    p_http_status integer default null
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    affected_place_id text;
begin
    update public.gremlin_place_media_assets
       set validation_state = 'broken',
           validation_reason = 'runtime_load_failure',
           last_http_status = p_http_status,
           failure_count = failure_count + 1,
           next_check_at = now() + interval '1 day',
           updated_at = now()
     where id = p_media_asset_id
       and validation_state = 'valid'
     returning place_id into affected_place_id;

    if affected_place_id is null then
        return false;
    end if;

    if not exists (
        select 1
        from public.gremlin_place_media_assets media
        join storage.objects object
          on object.bucket_id = media.storage_bucket
         and object.name = media.storage_path
        where media.place_id = affected_place_id
          and media.validation_state = 'valid'
          and coalesce(media.public_url, '') <> ''
    ) then
        update public.gremlin_place_catalog
           set state = 'hidden_no_media',
               state_reason = 'all_media_unavailable',
               valid_media_count = 0,
               hidden_at = coalesce(hidden_at, now()),
               next_evaluation_at = now() + interval '1 day',
               updated_at = now()
         where place_id = affected_place_id
           and not manual_override;
    end if;

    return true;
end;
$$;

revoke all on function public.gremlin_mark_media_failure(uuid, integer) from public, anon, authenticated;
grant execute on function public.gremlin_mark_media_failure(uuid, integer) to service_role;
