-- Recommendation weights are data, not constants embedded in the app.

create table if not exists public.gremlin_recommendation_weights (
    profile_key text primary key,
    taste numeric(6,3) not null check (taste >= 0),
    movement numeric(6,3) not null check (movement >= 0),
    quality numeric(6,3) not null check (quality >= 0),
    distance numeric(6,3) not null check (distance >= 0),
    time_fit numeric(6,3) not null check (time_fit >= 0),
    discovery numeric(6,3) not null check (discovery >= 0),
    updated_at timestamptz not null default now(),
    check (taste + movement + quality + distance + time_fit + discovery > 0)
);

insert into public.gremlin_recommendation_weights (
    profile_key, taste, movement, quality, distance, time_fit, discovery
) values ('default', 25, 25, 20, 15, 10, 5)
on conflict (profile_key) do nothing;

alter table public.gremlin_recommendation_weights enable row level security;
revoke all on public.gremlin_recommendation_weights from public, anon, authenticated;
grant select, insert, update on public.gremlin_recommendation_weights to service_role;
