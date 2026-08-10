-- PostgREST cannot infer ON CONFLICT(photo_name) from the old partial index.
-- A normal unique index still permits multiple NULL values and makes photo
-- metadata upserts deterministic.

create unique index if not exists place_photos_photo_name_full_uidx
    on public.place_photos(photo_name);

insert into public.gremlin_provider_policies (
    provider, operation, enabled, daily_call_limit, window_minutes,
    static_ttl, empty_retry, max_consecutive_empty
) values (
    'google_places', 'nearby_discovery_retry', true, 5, 1440,
    interval '30 days', interval '1 day', 2
)
on conflict (provider, operation) do update set
    daily_call_limit = excluded.daily_call_limit,
    window_minutes = excluded.window_minutes,
    updated_at = now();
