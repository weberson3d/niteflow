-- Cover Gremlin foreign keys used by feed, profile, moderation and event filters.
-- These indexes are additive and preserve all existing rows and policies.

create index if not exists gremlin_city_feed_items_place_idx
    on public.gremlin_city_feed_items(place_id);
create index if not exists gremlin_favorites_place_idx
    on public.gremlin_favorites(place_id);
create index if not exists gremlin_list_places_place_idx
    on public.gremlin_list_places(place_id);
create index if not exists gremlin_post_comments_user_idx
    on public.gremlin_post_comments(user_id);
create index if not exists gremlin_post_likes_user_idx
    on public.gremlin_post_likes(user_id);
create index if not exists gremlin_post_media_post_idx
    on public.gremlin_post_media(post_id);
create index if not exists gremlin_posts_visit_idx
    on public.gremlin_posts(visit_id);
create index if not exists gremlin_provider_daily_usage_policy_idx
    on public.gremlin_provider_daily_usage(provider, operation);
create index if not exists gremlin_pulse_reports_user_idx
    on public.gremlin_pulse_reports(user_id);
create index if not exists gremlin_pulse_reports_visit_idx
    on public.gremlin_pulse_reports(visit_id);
create index if not exists gremlin_recommendation_signals_place_idx
    on public.gremlin_recommendation_signals(place_id);
create index if not exists gremlin_reviews_visit_idx
    on public.gremlin_reviews(visit_id);
create index if not exists user_blocks_blocked_idx
    on public.user_blocks(blocked_id);
create index if not exists user_events_place_idx
    on public.user_events(place_id);
create index if not exists user_friendships_friend_idx
    on public.user_friendships(friend_id);
