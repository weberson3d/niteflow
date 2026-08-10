-- Location demand is processed as a shared 2 km cell. Keep provider calls
-- independent from app launches while reducing the first-cell wait to at most
-- one scheduler minute. Provider call windows and daily limits remain the
-- source of truth for idempotency and cost control.

create or replace function public.gremlin_is_allowed_place_type(place_type text)
returns boolean
language sql
immutable
parallel safe
set search_path = ''
as $$
    select
        coalesce(place_type, '') = any (array[
            'bar', 'pub', 'cocktail_bar', 'wine_bar', 'restaurant', 'cafe', 'coffee_shop',
            'night_club', 'bar_and_grill', 'hamburger_restaurant', 'pizza_restaurant',
            'fast_food_restaurant', 'family_restaurant', 'brunch_restaurant', 'diner',
            'sandwich_shop', 'bakery', 'dessert_shop', 'ice_cream_shop', 'tea_house',
            'snack_bar', 'food_court', 'park', 'city_park', 'museum', 'art_museum', 'history_museum',
            'science_museum', 'movie_theater', 'shopping_mall', 'tourist_attraction',
            'cultural_center', 'event_venue', 'convention_center', 'amusement_center', 'amusement_park',
            'bowling_alley', 'performing_arts_theater', 'concert_hall',
            'philharmonic_hall', 'opera_house', 'auditorium', 'live_music_venue',
            'art_gallery', 'zoo', 'aquarium', 'observation_deck', 'plaza',
            'stadium', 'sports_complex'
        ]::text[])
        or coalesce(place_type, '') ~ '^[a-z0-9]+(_[a-z0-9]+)*_restaurant$';
$$;

create or replace function public.gremlin_category_name(place_type text, display_name text)
returns text
language sql
immutable
parallel safe
set search_path = ''
as $$
    select coalesce(nullif(trim(display_name), ''), case
        when place_type ~ '_restaurant$' then 'Restaurante'
        when place_type ~ '_museum$' then 'Museu'
        else case place_type
            when 'bar' then 'Bar'
            when 'pub' then 'Pub'
            when 'cocktail_bar' then 'Bar de coquetéis'
            when 'wine_bar' then 'Bar de vinhos'
            when 'restaurant' then 'Restaurante'
            when 'cafe' then 'Cafeteria'
            when 'coffee_shop' then 'Cafeteria'
            when 'bakery' then 'Padaria e cafeteria'
            when 'dessert_shop' then 'Doceria'
            when 'ice_cream_shop' then 'Sorveteria'
            when 'tea_house' then 'Casa de chá'
            when 'night_club' then 'Casa noturna'
            when 'bar_and_grill' then 'Bar e grill'
            when 'snack_bar' then 'Lanchonete'
            when 'food_court' then 'Praça de alimentação'
            when 'park' then 'Parque'
            when 'city_park' then 'Parque urbano'
            when 'museum' then 'Museu'
            when 'movie_theater' then 'Cinema'
            when 'shopping_mall' then 'Shopping center'
            when 'tourist_attraction' then 'Atração turística'
            when 'cultural_center' then 'Espaço cultural'
            when 'event_venue' then 'Espaço de eventos'
            when 'convention_center' then 'Centro de convenções'
            when 'amusement_center' then 'Centro de entretenimento'
            when 'amusement_park' then 'Parque de diversões'
            when 'bowling_alley' then 'Boliche'
            when 'performing_arts_theater' then 'Teatro'
            when 'concert_hall' then 'Casa de shows'
            when 'philharmonic_hall' then 'Sala de concertos'
            when 'opera_house' then 'Teatro de ópera'
            when 'auditorium' then 'Auditório'
            when 'live_music_venue' then 'Música ao vivo'
            when 'art_gallery' then 'Galeria de arte'
            when 'zoo' then 'Zoológico'
            when 'aquarium' then 'Aquário'
            when 'observation_deck' then 'Mirante'
            when 'plaza' then 'Praça'
            when 'stadium' then 'Estádio'
            when 'sports_complex' then 'Complexo esportivo'
            else null
        end
    end);
$$;

do $$
declare
    existing_job bigint;
begin
    for existing_job in
        select jobid from cron.job where jobname = 'gremlin-catalog-demand'
    loop
        perform cron.unschedule(existing_job);
    end loop;
end;
$$;

select cron.schedule(
    'gremlin-catalog-demand',
    '* * * * *',
    $job$
    select net.http_post(
        url := 'https://nqdkjhvpchosgmdnaacf.supabase.co/functions/v1/gremlin-jobs',
        headers := jsonb_build_object(
            'content-type', 'application/json',
            'x-gremlin-job-secret', (
                select decrypted_secret from vault.decrypted_secrets
                where name = 'GREMLIN_JOB_SECRET' limit 1
            )
        ),
        body := '{"action":"catalog_demand"}'::jsonb,
        timeout_milliseconds := 120000
    );
    $job$
);

select * from public.gremlin_refresh_catalog_approval();

revoke all on function public.gremlin_is_allowed_place_type(text) from public, anon, authenticated;
revoke all on function public.gremlin_category_name(text, text) from public, anon, authenticated;
grant execute on function public.gremlin_is_allowed_place_type(text) to service_role;
grant execute on function public.gremlin_category_name(text, text) to service_role;
