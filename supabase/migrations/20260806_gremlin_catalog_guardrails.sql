-- Gremlin catalog guardrails.
-- The mobile client receives only physical leisure venues that are operational,
-- inside the requested radius, have a stored cover image and are not duplicates.

create or replace function public.gremlin_fold_text(value text)
returns text
language sql
immutable
parallel safe
set search_path = ''
as $$
    select translate(
        lower(coalesce(value, '')),
        'áàâãäéèêëíìîïóòôõöúùûüçñ',
        'aaaaaeeeeiiiiooooouuuucn'
    );
$$;

create or replace function public.gremlin_normalize_place_name(value text)
returns text
language sql
immutable
parallel safe
set search_path = ''
as $$
    select trim(regexp_replace(public.gremlin_fold_text(value), '[^a-z0-9]+', ' ', 'g'));
$$;

create or replace function public.gremlin_place_passes_guardrails(candidate public.places)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select
        candidate.business_status = 'OPERATIONAL'
        and candidate.latitude is not null
        and candidate.longitude is not null
        and candidate.latitude between -90 and 90
        and candidate.longitude between -180 and 180
        and coalesce(
            nullif(trim(candidate.formatted_address), ''),
            nullif(trim(candidate.short_formatted_address), ''),
            nullif(trim(candidate.vicinity), '')
        ) is not null
        and candidate.primary_type = any (array[
            'bar', 'pub', 'restaurant', 'cafe', 'coffee_shop',
            'night_club', 'bar_and_grill', 'hamburger_restaurant',
            'pizza_restaurant', 'snack_bar', 'food_court',
            'park', 'museum', 'movie_theater', 'shopping_mall',
            'tourist_attraction', 'cultural_center', 'event_venue',
            'amusement_center', 'amusement_park', 'bowling_alley',
            'performing_arts_theater', 'concert_hall', 'art_gallery',
            'zoo', 'aquarium', 'observation_deck', 'plaza'
        ]::text[])
        and public.gremlin_fold_text(candidate.name) !~
            '(^|[^a-z0-9])(distribuidora|conveniencia|posto de combustivel|gas station|supermercado|hipermercado|atacadista|atacadao|mercantil|escritorio|delivery|entrega|residencial|barbearia|barber shop|salao de beleza|beauty salon|tattoo|tatuagem|body piercing)([^a-z0-9]|$)'
        and public.gremlin_fold_text(candidate.name) !~
            '(^|[^a-z0-9])(deposito|disk|central|mundo|emporio|casa) (de )?bebidas([^a-z0-9]|$)'
        and coalesce(trim(candidate.cover_photo_url), '') <> ''
        and exists (
            select 1
            from storage.objects object
            where object.bucket_id = 'place-photos'
              and object.name = candidate.place_id || '/cover'
        );
$$;

create or replace function public.gremlin_place_is_eligible(requested_place_id text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    with requested as (
        select place.*
        from public.places place
        where place.place_id = requested_place_id
          and public.gremlin_place_passes_guardrails(place)
    )
    select exists (
        select 1
        from requested place
        where not exists (
            select 1
            from public.places duplicate
            where duplicate.place_id <> place.place_id
              and public.gremlin_place_passes_guardrails(duplicate)
              and public.gremlin_normalize_place_name(duplicate.name) =
                  public.gremlin_normalize_place_name(place.name)
              and round(duplicate.latitude::numeric, 3) = round(place.latitude::numeric, 3)
              and round(duplicate.longitude::numeric, 3) = round(place.longitude::numeric, 3)
              and (
                  coalesce(duplicate.user_ratings_total, 0),
                  coalesce(duplicate.rating, 0),
                  duplicate.place_id
              ) > (
                  coalesce(place.user_ratings_total, 0),
                  coalesce(place.rating, 0),
                  place.place_id
              )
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
            6371.0088 * 2 * asin(least(1::double precision, sqrt(
                power(sin(radians(candidate.latitude - parameters.latitude) / 2), 2) +
                cos(radians(parameters.latitude)) * cos(radians(candidate.latitude)) *
                power(sin(radians(candidate.longitude - parameters.longitude) / 2), 2)
            ))) as calculated_distance_km
        from public.places candidate
        cross join parameters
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
        to_jsonb(deduplicated) - 'id' - 'raw_json' - 'duplicate_rank' - 'calculated_distance_km' as place,
        round(deduplicated.calculated_distance_km::numeric, 3)::double precision as distance_km
    from deduplicated
    where deduplicated.duplicate_rank = 1
    order by deduplicated.calculated_distance_km,
             coalesce(deduplicated.user_ratings_total, 0) desc,
             coalesce(deduplicated.rating, 0) desc;
$$;

revoke all on function public.gremlin_fold_text(text) from public, anon, authenticated;
revoke all on function public.gremlin_normalize_place_name(text) from public, anon, authenticated;
revoke all on function public.gremlin_place_passes_guardrails(public.places) from public, anon, authenticated;
revoke all on function public.gremlin_place_is_eligible(text) from public, anon, authenticated;
revoke all on function public.gremlin_catalog_candidates(double precision, double precision, double precision, text) from public, anon, authenticated;

grant execute on function public.gremlin_fold_text(text) to service_role;
grant execute on function public.gremlin_normalize_place_name(text) to service_role;
grant execute on function public.gremlin_place_passes_guardrails(public.places) to service_role;
grant execute on function public.gremlin_place_is_eligible(text) to service_role;
grant execute on function public.gremlin_catalog_candidates(double precision, double precision, double precision, text) to service_role;

-- Preserve the test records for audit/history but remove them from every user-facing query.
update public.gremlin_post_comments
set status = 'hidden', updated_at = now()
where id = '89d0edce-e4c6-461d-ac9a-45ce09d9cf9a'
  and body = 'Comentário real no aparelho';

update public.gremlin_posts
set status = 'hidden', updated_at = now()
where id = '22236cee-f6bc-456b-91e7-fe3aac289763'
  and body = 'Agora no aparelho Gremlin';

update public.gremlin_reviews
set status = 'hidden', updated_at = now()
where id = '024443bc-fc1b-44fe-8ad2-ee51f0dd4d9c'
  and body = 'Teste cirúrgico no aparelho';
