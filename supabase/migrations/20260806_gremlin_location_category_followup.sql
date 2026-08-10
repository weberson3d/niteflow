-- Google can return a more specific primary type than the discovery group.
-- These two types are physical leisure/event venues and must not be confused
-- with generic offices, hotels, residences or services.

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
            'snack_bar', 'food_court', 'park', 'city_park', 'museum', 'art_museum',
            'history_museum', 'science_museum', 'movie_theater', 'shopping_mall',
            'tourist_attraction', 'cultural_center', 'event_venue', 'convention_center',
            'amusement_center', 'amusement_park', 'bowling_alley',
            'performing_arts_theater', 'concert_hall', 'philharmonic_hall',
            'opera_house', 'auditorium', 'live_music_venue', 'art_gallery', 'zoo',
            'aquarium', 'observation_deck', 'plaza', 'stadium', 'sports_complex'
        ]::text[])
        or coalesce(place_type, '') ~ '^[a-z0-9]+(_[a-z0-9]+)*_restaurant$';
$$;

select * from public.gremlin_refresh_catalog_approval();

revoke all on function public.gremlin_is_allowed_place_type(text) from public, anon, authenticated;
grant execute on function public.gremlin_is_allowed_place_type(text) to service_role;
