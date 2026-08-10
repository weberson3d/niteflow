-- Independent catalog approval and media moderation engine.
-- Recommendation is intentionally not part of this decision.

create table if not exists public.gremlin_place_media_assets (
    id uuid primary key default gen_random_uuid(),
    place_id text not null references public.places(place_id) on delete cascade,
    provider_photo_id uuid unique references public.place_photos(id) on delete cascade,
    post_media_id uuid unique references public.gremlin_post_media(id) on delete cascade,
    source text not null check (source in ('google_places', 'outscraper', 'official_place', 'verified_visit', 'community')),
    media_role text not null default 'gallery'
        check (media_role in ('environment', 'interior', 'food_drink_attraction', 'facade', 'verified_visit', 'gallery', 'logo')),
    storage_bucket text,
    storage_path text,
    public_url text,
    width integer,
    height integer,
    mime_type text,
    byte_size bigint,
    content_hash text,
    validation_state text not null default 'pending_review'
        check (validation_state in ('pending_review', 'valid', 'invalid', 'broken', 'needs_moderation')),
    validation_reason text,
    represents_place boolean,
    is_logo boolean,
    is_generic boolean,
    is_street_view boolean,
    is_inappropriate boolean,
    is_primary boolean not null default false,
    validated_at timestamptz,
    next_check_at timestamptz,
    last_http_status integer,
    failure_count integer not null default 0 check (failure_count >= 0),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (provider_photo_id is not null or post_media_id is not null or storage_path is not null)
);

create index if not exists gremlin_media_place_state_idx
    on public.gremlin_place_media_assets(place_id, validation_state, media_role);
create index if not exists gremlin_media_next_check_idx
    on public.gremlin_place_media_assets(next_check_at)
    where validation_state in ('valid', 'broken', 'needs_moderation');
create unique index if not exists gremlin_media_one_primary_idx
    on public.gremlin_place_media_assets(place_id)
    where is_primary and validation_state = 'valid';

alter table public.gremlin_place_media_assets enable row level security;
revoke all on public.gremlin_place_media_assets from anon, authenticated;
grant select, insert, update, delete on public.gremlin_place_media_assets to service_role;

create table if not exists public.gremlin_place_catalog (
    place_id text primary key references public.places(place_id) on delete cascade,
    city_key text not null,
    city_name text not null,
    neighborhood text,
    category_key text,
    category_name text,
    state text not null default 'candidate'
        check (state in (
            'candidate', 'pending_review', 'approved', 'rejected',
            'hidden_no_media', 'suspended', 'awaiting_refresh', 'permanently_closed'
        )),
    state_reason text not null default 'new_candidate',
    quality_score numeric(6,3) not null default 0 check (quality_score between 0 and 100),
    quality_threshold numeric(6,3) not null default 48 check (quality_threshold between 0 and 100),
    weighted_rating numeric(4,3),
    category_percentile numeric(6,5),
    source_confidence numeric(4,3) not null default 0 check (source_confidence between 0 and 1),
    valid_media_count integer not null default 0 check (valid_media_count >= 0),
    candidate_count_city integer not null default 0 check (candidate_count_city >= 0),
    candidate_count_category integer not null default 0 check (candidate_count_category >= 0),
    duplicate_of text references public.places(place_id) on delete set null,
    open_fraud_reports integer not null default 0 check (open_fraud_reports >= 0),
    approval_factors jsonb not null default '{}'::jsonb,
    approval_version integer not null default 1,
    manual_override boolean not null default false,
    evaluated_at timestamptz,
    next_evaluation_at timestamptz,
    approved_at timestamptz,
    hidden_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists gremlin_catalog_visible_city_idx
    on public.gremlin_place_catalog(city_key, category_key, quality_score desc)
    where state = 'approved';
create index if not exists gremlin_catalog_state_refresh_idx
    on public.gremlin_place_catalog(state, next_evaluation_at);
create index if not exists gremlin_catalog_duplicate_idx
    on public.gremlin_place_catalog(duplicate_of)
    where duplicate_of is not null;

alter table public.gremlin_place_catalog enable row level security;
revoke all on public.gremlin_place_catalog from anon, authenticated;
grant select, insert, update, delete on public.gremlin_place_catalog to service_role;

create or replace function public.gremlin_extract_city(address text, short_address text, area_key text)
returns text
language sql
immutable
parallel safe
set search_path = ''
as $$
    select trim(coalesce(
        (regexp_match(coalesce(address, ''), ',\s*([^,]+)\s*-\s*[A-Z]{2}(?:,|$)'))[1],
        nullif(regexp_replace(coalesce(short_address, ''), '^.*,\s*', ''), ''),
        nullif(area_key, ''),
        'Cidade não identificada'
    ));
$$;

create or replace function public.gremlin_is_allowed_place_type(place_type text)
returns boolean
language sql
immutable
parallel safe
set search_path = ''
as $$
    select coalesce(place_type, '') = any (array[
        'bar', 'pub', 'cocktail_bar', 'wine_bar', 'restaurant', 'cafe', 'coffee_shop',
        'night_club', 'bar_and_grill', 'hamburger_restaurant', 'pizza_restaurant',
        'snack_bar', 'food_court', 'park', 'museum', 'movie_theater', 'shopping_mall',
        'tourist_attraction', 'cultural_center', 'event_venue', 'amusement_center',
        'amusement_park', 'bowling_alley', 'performing_arts_theater', 'concert_hall',
        'art_gallery', 'zoo', 'aquarium', 'observation_deck', 'plaza'
    ]::text[]);
$$;

create or replace function public.gremlin_is_blocked_place_name(place_name text)
returns boolean
language sql
immutable
parallel safe
set search_path = ''
as $$
    select public.gremlin_fold_text(place_name) ~
        '(^|[^a-z0-9])(distribuidora|conveniencia|mercearia|posto de combustivel|gas station|supermercado|hipermercado|atacadista|atacadao|mercantil|escritorio|delivery|entrega|residencial|barbearia|barber shop|salao de beleza|beauty salon|tattoo|tatuagem|body piercing)([^a-z0-9]|$)'
        or public.gremlin_fold_text(place_name) ~
        '(^|[^a-z0-9])(deposito|disk|central|mundo|emporio|casa) (de )?bebidas([^a-z0-9]|$)';
$$;

create or replace function public.gremlin_category_name(place_type text, display_name text)
returns text
language sql
immutable
parallel safe
set search_path = ''
as $$
    select coalesce(nullif(trim(display_name), ''), case place_type
        when 'bar' then 'Bar'
        when 'pub' then 'Pub'
        when 'cocktail_bar' then 'Bar de coquetéis'
        when 'wine_bar' then 'Bar de vinhos'
        when 'restaurant' then 'Restaurante'
        when 'cafe' then 'Cafeteria'
        when 'coffee_shop' then 'Cafeteria'
        when 'night_club' then 'Casa noturna'
        when 'bar_and_grill' then 'Bar e grill'
        when 'hamburger_restaurant' then 'Hamburgueria'
        when 'pizza_restaurant' then 'Pizzaria'
        when 'snack_bar' then 'Lanchonete'
        when 'food_court' then 'Praça de alimentação'
        when 'park' then 'Parque'
        when 'museum' then 'Museu'
        when 'movie_theater' then 'Cinema'
        when 'shopping_mall' then 'Shopping center'
        when 'tourist_attraction' then 'Atração turística'
        when 'cultural_center' then 'Espaço cultural'
        when 'event_venue' then 'Espaço de eventos'
        when 'amusement_center' then 'Centro de entretenimento'
        when 'amusement_park' then 'Parque de diversões'
        when 'bowling_alley' then 'Boliche'
        when 'performing_arts_theater' then 'Teatro'
        when 'concert_hall' then 'Casa de shows'
        when 'art_gallery' then 'Galeria de arte'
        when 'zoo' then 'Zoológico'
        when 'aquarium' then 'Aquário'
        when 'observation_deck' then 'Mirante'
        when 'plaza' then 'Praça'
        else null
    end);
$$;

-- Register every Google photo without declaring unaudited content valid.
insert into public.gremlin_place_media_assets (
    id, place_id, provider_photo_id, source, media_role,
    storage_bucket, storage_path, public_url, width, height, mime_type,
    byte_size, content_hash, validation_state, validation_reason,
    represents_place, is_logo, is_generic, is_street_view, is_inappropriate,
    is_primary, validated_at, next_check_at, updated_at
)
select
    photo.id, photo.place_id, photo.id, 'google_places', 'gallery',
    case when object.id is null then null else 'place-photos' end,
    object.name, photo.storage_url, photo.width, photo.height,
    object.metadata->>'mimetype',
    nullif(object.metadata->>'size', '')::bigint,
    trim(both '"' from coalesce(object.metadata->>'eTag', '')),
    case
        when object.id is null and photo.storage_url is not null then 'broken'
        when object.id is null then 'pending_review'
        when coalesce(object.metadata->>'mimetype', '') not like 'image/%' then 'invalid'
        when coalesce((object.metadata->>'size')::bigint, 0) < 20000 then 'invalid'
        when least(coalesce(photo.width, 0), coalesce(photo.height, 0)) < 400
          or greatest(coalesce(photo.width, 0), coalesce(photo.height, 0)) < 600 then 'invalid'
        else 'needs_moderation'
    end,
    case
        when object.id is null and photo.storage_url is not null then 'storage_object_missing'
        when object.id is null then 'media_not_downloaded'
        when coalesce(object.metadata->>'mimetype', '') not like 'image/%' then 'not_an_image'
        when coalesce((object.metadata->>'size')::bigint, 0) < 20000 then 'file_too_small'
        when least(coalesce(photo.width, 0), coalesce(photo.height, 0)) < 400
          or greatest(coalesce(photo.width, 0), coalesce(photo.height, 0)) < 600 then 'resolution_too_low'
        else 'semantic_review_required'
    end,
    null, null, null,
    public.gremlin_fold_text(coalesce(photo.photo_name, photo.photo_reference)) like '%street view%',
    null,
    coalesce(object.name = photo.place_id || '/cover', false),
    null,
    case when object.id is null then now() + interval '7 days' else null end,
    now()
from public.place_photos photo
left join storage.objects object
  on object.bucket_id = 'place-photos'
 and object.name = photo.place_id || '/cover'
 and photo.storage_url is not null
on conflict (provider_photo_id) do update set
    storage_bucket = excluded.storage_bucket,
    storage_path = excluded.storage_path,
    public_url = excluded.public_url,
    width = excluded.width,
    height = excluded.height,
    mime_type = excluded.mime_type,
    byte_size = excluded.byte_size,
    content_hash = excluded.content_hash,
    validation_state = case
        when public.gremlin_place_media_assets.content_hash is not distinct from excluded.content_hash
          and public.gremlin_place_media_assets.validation_state in ('valid', 'invalid')
            then public.gremlin_place_media_assets.validation_state
        else excluded.validation_state
    end,
    validation_reason = case
        when public.gremlin_place_media_assets.content_hash is not distinct from excluded.content_hash
          and public.gremlin_place_media_assets.validation_state in ('valid', 'invalid')
            then public.gremlin_place_media_assets.validation_reason
        else excluded.validation_reason
    end,
    is_primary = excluded.is_primary,
    updated_at = now();

-- Visual review performed against the stored bytes on 2026-08-06.
update public.gremlin_place_media_assets
set validation_state = 'valid',
    validation_reason = 'manual_visual_review_2026_08_06',
    represents_place = true,
    is_logo = false,
    is_generic = false,
    is_street_view = false,
    is_inappropriate = false,
    media_role = 'food_drink_attraction',
    validated_at = now(),
    next_check_at = now() + interval '30 days',
    updated_at = now()
where source = 'google_places'
  and place_id = any(array[
    'ChIJsVMBDxRR3ZIROWX2l-PRTAE','ChIJfezsq6dR3ZIRr_7L01QjkaE','ChIJkfF20mdQ3ZIRekUy5dvbotY',
    'ChIJrRgoAFNR3ZIRpf8plB_m2ts','ChIJwbaWlhtR3ZIRi136HCL4Mug','ChIJT7XOkgNR3ZIRT-LlZ7NfTrk',
    'ChIJj10uglpQ3ZIR4S3WaDBYD-I','ChIJL3budpZR3ZIRDEb6TsvbkmY','ChIJfZheopJR3ZIR3hYR44sjHzo',
    'ChIJaTkZpXNR3ZIRTOC0WoJkh5A','ChIJgVefEQBR3ZIR0x3EQ0_M1uU','ChIJQ7atWmxR3ZIRppSn6NE1Fu0',
    'ChIJbSkWrPxR3ZIRji_PDYCOQd4','ChIJF0NAZrlR3ZIR-tD_j9CuF9o','ChIJz39PDABR3ZIRkPKdR6a8Jpw',
    'ChIJpYXoibBR3ZIRMh8CL0SaZLQ','ChIJu5F8kXxR3ZIRHILqLM3mFwU','ChIJPZCQBWpR3ZIRpDemGzA0EfE',
    'ChIJOQohP-1R3ZIR4GmqTmww2oI','ChIJQ_VI2T9Q3ZIR98sbYbix1PI','ChIJSW-I89dR3ZIRRKa3wpzjX2M',
    'ChIJnaW8WUpR3ZIR61jrEZv1Bns','ChIJQVS6bTJR3ZIRYNpUij5r5Do','ChIJB7oRnwJR3ZIRcraXjkfy_jE',
    'ChIJQ6UwXwBF3ZIRodnq0g6gW0E','ChIJRZDX4-ZP3ZIRaFNOv70W_4s','ChIJ7QIBz7FR3ZIRkZMoyUonJwU',
    'ChIJv8P9x_9Q3ZIR00GmTcSKITE','ChIJd7OzA65R3ZIRnJvUe2veM-s','ChIJ35jclttP3ZIR_MdK5eJfse4',
    'ChIJh0HhbRtR3ZIRdPat98vPv2s','ChIJQ2pqNQBP3ZIRAfMFywOiT3w','ChIJKbF2CmRR3ZIR7S-eYm1E4-4',
    'ChIJ9Zhb4xZR3ZIRkw6k_IBy1VQ','ChIJjyA1njlR3ZIRety-qAhjk6o','ChIJpZ3XP1tQ3ZIRcle_jRDnxZc',
    'ChIJO-23GbtR3ZIRUCvxD1kA8eQ','ChIJLbUfXgBR3ZIRmUcXymg0yN0','ChIJd8orWgBR3ZIRnqKtMe3GoEg',
    'ChIJ9baZyBpR3ZIRA5gW6kO_uvM','ChIJE_Fae8mzwpIR09F9rllmVcE','ChIJq-hGdJtP3ZIRyYOcB3yKd-0',
    'ChIJw9rgDABR3ZIRNtSlZGn4SO8','ChIJ970rMQBR3ZIRn9Erelanvww','ChIJIaY5oxxR3ZIRcRLfKHx4a0U'
  ]::text[])
  and storage_path is not null;

update public.gremlin_place_media_assets
set validation_state = 'invalid',
    validation_reason = case place_id
        when 'ChIJXTqQUMVR3ZIRHk3dDjwT40k' then 'does_not_show_establishment'
        when 'ChIJvx1oYWpR3ZIRpekXtgyZCTU' then 'generic_promotional_image'
        when 'ChIJf7H1p99R3ZIROq_LOsptkCc' then 'does_not_represent_establishment'
        when 'ChIJZf5oTohR3ZIRvkHhI4ENJnU' then 'map_screenshot'
        when 'ChIJcfPDE-9Q3ZIRV1HU3LTY0fU' then 'insufficient_visual_quality'
        when 'ChIJwYbSTtNP3ZIRkV3ByT_8_fw' then 'does_not_show_establishment'
    end,
    represents_place = false,
    is_logo = false,
    is_generic = place_id in ('ChIJvx1oYWpR3ZIRpekXtgyZCTU','ChIJwYbSTtNP3ZIRkV3ByT_8_fw'),
    is_street_view = false,
    is_inappropriate = false,
    validated_at = now(),
    next_check_at = null,
    updated_at = now()
where source = 'google_places'
  and place_id = any(array[
    'ChIJXTqQUMVR3ZIRHk3dDjwT40k','ChIJvx1oYWpR3ZIRpekXtgyZCTU',
    'ChIJf7H1p99R3ZIROq_LOsptkCc','ChIJZf5oTohR3ZIRvkHhI4ENJnU',
    'ChIJcfPDE-9Q3ZIRV1HU3LTY0fU','ChIJwYbSTtNP3ZIRkV3ByT_8_fw'
  ]::text[]);

create or replace function public.gremlin_refresh_catalog_approval()
returns table(catalog_state text, amount bigint)
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.gremlin_place_catalog (
        place_id, city_key, city_name, neighborhood, category_key, category_name,
        state, state_reason, quality_score, quality_threshold, weighted_rating,
        category_percentile, source_confidence, valid_media_count,
        candidate_count_city, candidate_count_category, duplicate_of,
        open_fraud_reports, approval_factors, approval_version,
        evaluated_at, next_evaluation_at, approved_at, hidden_at, updated_at
    )
    with interaction_stats as (
        select place.place_id,
               (select count(*) from public.gremlin_visits visit where visit.place_id = place.place_id) as visits,
               (select count(*) from public.gremlin_favorites favorite where favorite.place_id = place.place_id) as favorites,
               (select count(*) from public.gremlin_reviews review where review.place_id = place.place_id and review.status = 'published') as reviews
        from public.places place
    ),
    report_stats as (
        select place.place_id,
               count(report.id) filter (
                   where report.status = 'open'
                     and public.gremlin_fold_text(report.reason) ~ '(^|[^a-z0-9])(fraude|fraudulento|golpe)([^a-z0-9]|$)'
               )::integer as fraud_reports
        from public.places place
        left join public.content_reports report
          on report.content_type = 'place' and report.content_id = place.place_id
        group by place.place_id
    ),
    media_stats as (
        select place.place_id,
               count(media.id) filter (where media.validation_state = 'valid')::integer as valid_media,
               count(media.id)::integer as known_media
        from public.places place
        left join public.gremlin_place_media_assets media on media.place_id = place.place_id
        group by place.place_id
    ),
    source_stats as (
        select place.place_id,
               coalesce(max(case
                   when source.query_status = 'success' and (source.expires_at is null or source.expires_at >= now()) then 0.95
                   when source.query_status = 'success' then 0.65
                   when source.query_status = 'pending' then 0.50
                   when source.query_status = 'empty' then 0.45
                   else 0.30
               end), 0.30)::numeric as confidence,
               bool_or(source.expires_at is not null and source.expires_at < now()) as expired
        from public.places place
        left join public.gremlin_source_records source
          on source.entity_kind = 'place'
         and source.entity_id = place.place_id
         and source.provider = 'google_places'
         and source.data_kind = 'catalog'
        group by place.place_id
    ),
    base as (
        select
            place.*,
            public.gremlin_extract_city(
                place.formatted_address,
                coalesce(place.short_formatted_address, place.vicinity),
                place.source_area_key
            ) as derived_city,
            public.gremlin_normalize_place_name(public.gremlin_extract_city(
                place.formatted_address,
                coalesce(place.short_formatted_address, place.vicinity),
                place.source_area_key
            )) as derived_city_key,
            coalesce(interaction.visits, 0) + coalesce(interaction.favorites, 0) + coalesce(interaction.reviews, 0) as community_activity,
            coalesce(report.fraud_reports, 0) as fraud_reports,
            coalesce(media.valid_media, 0) as valid_media,
            coalesce(media.known_media, 0) as known_media,
            source.confidence,
            coalesce(source.expired, false) as source_expired,
            coalesce(movement.ever_had_live, false) or movement.last_historical_percent is not null as movement_supported,
            first_value(place.place_id) over (
                partition by public.gremlin_normalize_place_name(place.name),
                             round(place.latitude::numeric, 3), round(place.longitude::numeric, 3)
                order by coalesce(place.user_ratings_total, 0) desc,
                         coalesce(place.rating, 0) desc, place.place_id desc
            ) as canonical_place_id,
            count(*) over (
                partition by public.gremlin_normalize_place_name(place.name),
                             round(place.latitude::numeric, 3), round(place.longitude::numeric, 3)
            ) as duplicate_count
        from public.places place
        left join interaction_stats interaction on interaction.place_id = place.place_id
        left join report_stats report on report.place_id = place.place_id
        left join media_stats media on media.place_id = place.place_id
        left join source_stats source on source.place_id = place.place_id
        left join public.place_live_movement movement on movement.place_id = place.place_id
    ),
    benchmarks as (
        select derived_city_key, primary_type,
               coalesce(avg(rating) filter (where rating between 1 and 5), 3.5) as city_category_rating,
               greatest(3, coalesce(percentile_cont(0.5) within group (order by user_ratings_total)
                   filter (where user_ratings_total is not null), 3)) as review_benchmark,
               greatest(1, coalesce(max(user_ratings_total), 1)) as max_reviews,
               count(*)::integer as category_candidates
        from base
        group by derived_city_key, primary_type
    ),
    weighted as (
        select base.*,
               benchmark.city_category_rating,
               benchmark.review_benchmark,
               benchmark.max_reviews,
               benchmark.category_candidates,
               count(*) over (partition by base.derived_city_key)::integer as city_candidates,
               greatest(1, max(base.community_activity) over (partition by base.derived_city_key)) as max_city_activity,
               case
                   when coalesce(base.rating, 0) <= 0 then benchmark.city_category_rating
                   else (
                       coalesce(base.user_ratings_total, 0)::numeric /
                           (coalesce(base.user_ratings_total, 0) + benchmark.review_benchmark)
                   ) * base.rating + (
                       benchmark.review_benchmark /
                           (coalesce(base.user_ratings_total, 0) + benchmark.review_benchmark)
                   ) * benchmark.city_category_rating
               end as bayesian_rating
        from base
        join benchmarks benchmark
          on benchmark.derived_city_key = base.derived_city_key
         and benchmark.primary_type is not distinct from base.primary_type
    ),
    scored as (
        select weighted.*,
               least(100::numeric, greatest(0::numeric,
                   (bayesian_rating / 5 * 40)
                   + case when valid_media > 0 then least(15, 12 + (valid_media - 1) * 1.5) else 0 end
                   + (
                       (case when coalesce(formatted_address, short_formatted_address, vicinity) is not null then 1 else 0 end) +
                       (case when national_phone_number is not null then 1 else 0 end) +
                       (case when website_uri is not null then 1 else 0 end) +
                       (case when regular_opening_hours is not null then 1 else 0 end) +
                       (case when price_level is not null then 1 else 0 end) +
                       (case when primary_type_display_name is not null then 1 else 0 end)
                     )::numeric / 6 * 15
                   + case when regular_opening_hours is not null then 4 else 0 end
                   + case when movement_supported then 5 else 0 end
                   + case when community_activity > 0
                       then ln(community_activity + 1) / ln(max_city_activity + 1) * 7 else 0 end
                   + confidence * 10
                   + case when coalesce(user_ratings_total, 0) > 0
                       then least(4, ln(user_ratings_total + 1) / ln(max_reviews + 1) * 4) else 0 end
                   - least(25, fraud_reports * 25)
               )) as raw_quality
        from weighted
    ),
    thresholds as (
        select derived_city_key, primary_type,
               greatest(48::numeric, case
                   when max(city_candidates) >= 100 then percentile_cont(0.60) within group (order by raw_quality)
                   when max(city_candidates) >= 40 then percentile_cont(0.50) within group (order by raw_quality)
                   when max(city_candidates) >= 15 then percentile_cont(0.40) within group (order by raw_quality)
                   else percentile_cont(0.25) within group (order by raw_quality)
               end) as adaptive_threshold
        from scored
        group by derived_city_key, primary_type
    ),
    final as (
        select scored.*, threshold.adaptive_threshold,
               percent_rank() over (
                   partition by scored.derived_city_key, scored.primary_type
                   order by scored.raw_quality
               ) as quality_percentile
        from scored
        join thresholds threshold
          on threshold.derived_city_key = scored.derived_city_key
         and threshold.primary_type is not distinct from scored.primary_type
    )
    select
        final.place_id,
        final.derived_city_key,
        final.derived_city,
        detail.neighborhood,
        final.primary_type,
        public.gremlin_category_name(final.primary_type, final.primary_type_display_name),
        case
            when final.business_status = 'CLOSED_PERMANENTLY' then 'permanently_closed'
            when final.fraud_reports > 0 then 'suspended'
            when final.business_status is distinct from 'OPERATIONAL' then 'awaiting_refresh'
            when final.latitude is null or final.longitude is null
              or final.latitude not between -90 and 90 or final.longitude not between -180 and 180 then 'rejected'
            when coalesce(nullif(trim(final.formatted_address), ''), nullif(trim(final.short_formatted_address), ''), nullif(trim(final.vicinity), '')) is null then 'rejected'
            when not public.gremlin_is_allowed_place_type(final.primary_type) then 'rejected'
            when public.gremlin_is_blocked_place_name(final.name) then 'rejected'
            when final.duplicate_count > 1 and final.place_id <> final.canonical_place_id then 'rejected'
            when final.valid_media = 0 then 'hidden_no_media'
            when final.source_expired then 'awaiting_refresh'
            when final.confidence < 0.40 then 'pending_review'
            when final.raw_quality >= final.adaptive_threshold then 'approved'
            else 'rejected'
        end,
        case
            when final.business_status = 'CLOSED_PERMANENTLY' then 'closed_permanently'
            when final.fraud_reports > 0 then 'open_fraud_report'
            when final.business_status is distinct from 'OPERATIONAL' then 'operation_requires_refresh'
            when final.latitude is null or final.longitude is null
              or final.latitude not between -90 and 90 or final.longitude not between -180 and 180 then 'invalid_location'
            when coalesce(nullif(trim(final.formatted_address), ''), nullif(trim(final.short_formatted_address), ''), nullif(trim(final.vicinity), '')) is null then 'missing_physical_address'
            when not public.gremlin_is_allowed_place_type(final.primary_type) then 'incompatible_category'
            when public.gremlin_is_blocked_place_name(final.name) then 'incompatible_business'
            when final.duplicate_count > 1 and final.place_id <> final.canonical_place_id then 'duplicate_place'
            when final.valid_media = 0 then 'no_valid_media'
            when final.source_expired then 'external_data_expired'
            when final.confidence < 0.40 then 'source_confidence_too_low'
            when final.raw_quality >= final.adaptive_threshold then 'quality_threshold_met'
            else 'quality_below_adaptive_threshold'
        end,
        round(final.raw_quality::numeric, 3), round(final.adaptive_threshold::numeric, 3),
        round(final.bayesian_rating::numeric, 3), round(final.quality_percentile::numeric, 5),
        round(final.confidence, 3), final.valid_media, final.city_candidates,
        final.category_candidates,
        case when final.duplicate_count > 1 and final.place_id <> final.canonical_place_id then final.canonical_place_id else null end,
        final.fraud_reports,
        jsonb_build_object(
            'weighted_rating', round(final.bayesian_rating::numeric, 3),
            'google_rating', final.rating,
            'google_review_count', final.user_ratings_total,
            'review_benchmark', final.review_benchmark,
            'valid_media_count', final.valid_media,
            'known_media_count', final.known_media,
            'movement_supported', final.movement_supported,
            'community_activity', final.community_activity,
            'source_confidence', round(final.confidence, 3),
            'city_candidates', final.city_candidates,
            'category_candidates', final.category_candidates,
            'adaptive_threshold', round(final.adaptive_threshold::numeric, 3)
        ),
        1,
        now(),
        case
            when final.fraud_reports > 0 then null
            when final.valid_media = 0 then now() + interval '7 days'
            when final.business_status is distinct from 'OPERATIONAL' or final.source_expired then now() + interval '1 day'
            else now() + interval '7 days'
        end,
        case when final.raw_quality >= final.adaptive_threshold
               and final.valid_media > 0 and final.business_status = 'OPERATIONAL'
               and public.gremlin_is_allowed_place_type(final.primary_type)
               and not public.gremlin_is_blocked_place_name(final.name)
               and not (final.duplicate_count > 1 and final.place_id <> final.canonical_place_id)
               and final.fraud_reports = 0 and not final.source_expired
             then coalesce(existing.approved_at, now()) else existing.approved_at end,
        case when final.valid_media = 0 then coalesce(existing.hidden_at, now()) else null end,
        now()
    from final
    left join public.gremlin_place_details detail on detail.place_id = final.place_id
    left join public.gremlin_place_catalog existing on existing.place_id = final.place_id
    on conflict (place_id) do update set
        city_key = excluded.city_key,
        city_name = excluded.city_name,
        neighborhood = excluded.neighborhood,
        category_key = excluded.category_key,
        category_name = excluded.category_name,
        state = excluded.state,
        state_reason = excluded.state_reason,
        quality_score = excluded.quality_score,
        quality_threshold = excluded.quality_threshold,
        weighted_rating = excluded.weighted_rating,
        category_percentile = excluded.category_percentile,
        source_confidence = excluded.source_confidence,
        valid_media_count = excluded.valid_media_count,
        candidate_count_city = excluded.candidate_count_city,
        candidate_count_category = excluded.candidate_count_category,
        duplicate_of = excluded.duplicate_of,
        open_fraud_reports = excluded.open_fraud_reports,
        approval_factors = excluded.approval_factors,
        approval_version = excluded.approval_version,
        evaluated_at = excluded.evaluated_at,
        next_evaluation_at = excluded.next_evaluation_at,
        approved_at = excluded.approved_at,
        hidden_at = excluded.hidden_at,
        updated_at = now()
    where not public.gremlin_place_catalog.manual_override;

    return query
    select catalog.state, count(*)
    from public.gremlin_place_catalog catalog
    group by catalog.state
    order by catalog.state;
end;
$$;

select * from public.gremlin_refresh_catalog_approval();

-- From this point on every user-facing place must be approved and have a
-- currently valid primary media asset. The recommendation RPC inherits this rule.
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
              select 1 from public.gremlin_place_media_assets media
              where media.place_id = candidate.place_id
                and media.validation_state = 'valid'
                and media.is_primary
                and coalesce(media.public_url, '') <> ''
          )
    );
$$;

create or replace function public.gremlin_queue_place_approval()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    city text := public.gremlin_extract_city(
        new.formatted_address, coalesce(new.short_formatted_address, new.vicinity), new.source_area_key
    );
begin
    insert into public.gremlin_place_catalog (
        place_id, city_key, city_name, category_key, category_name,
        state, state_reason, next_evaluation_at, updated_at
    ) values (
        new.place_id, public.gremlin_normalize_place_name(city), city,
        new.primary_type, public.gremlin_category_name(new.primary_type, new.primary_type_display_name),
        'candidate', 'catalog_changed', now(), now()
    )
    on conflict (place_id) do update set
        city_key = excluded.city_key,
        city_name = excluded.city_name,
        category_key = excluded.category_key,
        category_name = excluded.category_name,
        state = case when public.gremlin_place_catalog.manual_override
                     then public.gremlin_place_catalog.state else 'awaiting_refresh' end,
        state_reason = case when public.gremlin_place_catalog.manual_override
                            then public.gremlin_place_catalog.state_reason else 'catalog_changed' end,
        next_evaluation_at = case when public.gremlin_place_catalog.manual_override
                                  then public.gremlin_place_catalog.next_evaluation_at else now() end,
        updated_at = now();
    return new;
end;
$$;

drop trigger if exists gremlin_queue_place_approval_trigger on public.places;
create trigger gremlin_queue_place_approval_trigger
after insert or update of business_status, name, latitude, longitude, formatted_address,
    short_formatted_address, vicinity, primary_type, primary_type_display_name,
    rating, user_ratings_total, regular_opening_hours, cover_photo_url, google_data_fetched_at
on public.places
for each row execute function public.gremlin_queue_place_approval();

revoke all on function public.gremlin_extract_city(text, text, text) from public, anon, authenticated;
revoke all on function public.gremlin_is_allowed_place_type(text) from public, anon, authenticated;
revoke all on function public.gremlin_is_blocked_place_name(text) from public, anon, authenticated;
revoke all on function public.gremlin_category_name(text, text) from public, anon, authenticated;
revoke all on function public.gremlin_refresh_catalog_approval() from public, anon, authenticated;
revoke all on function public.gremlin_queue_place_approval() from public, anon, authenticated;

grant execute on function public.gremlin_extract_city(text, text, text) to service_role;
grant execute on function public.gremlin_is_allowed_place_type(text) to service_role;
grant execute on function public.gremlin_is_blocked_place_name(text) to service_role;
grant execute on function public.gremlin_category_name(text, text) to service_role;
grant execute on function public.gremlin_refresh_catalog_approval() to service_role;
grant execute on function public.gremlin_queue_place_approval() to service_role;
