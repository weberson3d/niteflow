-- Gremlin: domínio de preferências, recomendação, experiências e comunidade.
-- Firebase permanece como provedor de identidade; escritas passam pela Edge Function
-- gremlin-api com service role. RLS fica ativa e não há políticas anônimas de escrita.

alter table public.social_profiles
    add column if not exists profile_visibility text not null default 'public'
        check (profile_visibility in ('public', 'friends', 'private')),
    add column if not exists activity_visibility text not null default 'friends'
        check (activity_visibility in ('public', 'friends', 'private')),
    add column if not exists stats_visibility text not null default 'friends'
        check (stats_visibility in ('public', 'friends', 'private')),
    add column if not exists city text,
    add column if not exists onboarding_completed boolean not null default false;

alter table public.user_events
    add column if not exists place_id text references public.places(place_id) on delete set null,
    add column if not exists category text,
    add column if not exists address text,
    add column if not exists image_url text,
    add column if not exists starts_at timestamptz,
    add column if not exists ends_at timestamptz;

create table if not exists public.gremlin_preferences (
    user_id text primary key references public.social_profiles(user_id) on delete cascade,
    favorite_categories text[] not null default '{}',
    favorite_cuisines text[] not null default '{}',
    favorite_music text[] not null default '{}',
    atmosphere text not null default 'balanced'
        check (atmosphere in ('quiet', 'busy', 'balanced')),
    price_min integer not null default 1 check (price_min between 1 and 4),
    price_max integer not null default 4 check (price_max between 1 and 4 and price_max >= price_min),
    max_distance_km numeric(6,2) not null default 15 check (max_distance_km between 1 and 250),
    usual_companions text[] not null default '{}',
    excluded_categories text[] not null default '{}',
    accessibility_required boolean not null default false,
    updated_at timestamptz not null default now()
);

create table if not exists public.gremlin_place_details (
    place_id text primary key references public.places(place_id) on delete cascade,
    description text,
    neighborhood text,
    city text,
    price_tier integer check (price_tier between 1 and 4),
    live_music boolean,
    environment text check (environment in ('indoor', 'outdoor', 'both')),
    good_for_date boolean,
    good_for_family boolean,
    accessible boolean,
    contact_phone text,
    contact_website text,
    tags text[] not null default '{}',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.gremlin_recommendation_signals (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    place_id text references public.places(place_id) on delete cascade,
    signal_type text not null check (signal_type in (
        'impression', 'view', 'dwell', 'accepted', 'dismissed', 'disliked',
        'favorite', 'unfavorite', 'search', 'filter', 'route_opened',
        'visit_confirmed', 'reviewed', 'posted'
    )),
    context_intent text,
    reason text,
    dwell_ms bigint check (dwell_ms is null or dwell_ms >= 0),
    metadata jsonb not null default '{}',
    created_at timestamptz not null default now()
);

create index if not exists gremlin_signals_user_created_idx
    on public.gremlin_recommendation_signals(user_id, created_at desc);
create index if not exists gremlin_signals_user_place_idx
    on public.gremlin_recommendation_signals(user_id, place_id, created_at desc);

create table if not exists public.gremlin_favorites (
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    place_id text not null references public.places(place_id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (user_id, place_id)
);

create table if not exists public.gremlin_visits (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    place_id text not null references public.places(place_id) on delete cascade,
    visited_at timestamptz not null default now(),
    confirmed_at timestamptz not null default now(),
    confirmation_method text not null default 'user'
        check (confirmation_method in ('user', 'location', 'route')),
    companions text[] not null default '{}',
    movement_level integer check (movement_level between 1 and 4),
    visibility text not null default 'friends'
        check (visibility in ('public', 'friends', 'private')),
    created_at timestamptz not null default now()
);

create index if not exists gremlin_visits_user_idx
    on public.gremlin_visits(user_id, visited_at desc);
create index if not exists gremlin_visits_place_idx
    on public.gremlin_visits(place_id, visited_at desc);

create table if not exists public.gremlin_pulse_reports (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    place_id text not null references public.places(place_id) on delete cascade,
    visit_id uuid references public.gremlin_visits(id) on delete set null,
    movement_level integer not null check (movement_level between 1 and 4),
    reported_at timestamptz not null default now()
);

create index if not exists gremlin_pulse_place_idx
    on public.gremlin_pulse_reports(place_id, reported_at desc);

create table if not exists public.gremlin_reviews (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    place_id text not null references public.places(place_id) on delete cascade,
    visit_id uuid references public.gremlin_visits(id) on delete set null,
    rating numeric(2,1) not null check (rating between 1 and 5),
    service_rating integer check (service_rating between 1 and 5),
    ambience_rating integer check (ambience_rating between 1 and 5),
    price_rating integer check (price_rating between 1 and 5),
    experience_rating integer check (experience_rating between 1 and 5),
    body text not null default '' check (char_length(body) <= 2000),
    movement_level integer check (movement_level between 1 and 4),
    recommended_for text[] not null default '{}',
    verified_visit boolean not null default false,
    status text not null default 'published'
        check (status in ('published', 'hidden', 'removed')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists gremlin_reviews_place_idx
    on public.gremlin_reviews(place_id, created_at desc) where status = 'published';
create index if not exists gremlin_reviews_user_idx
    on public.gremlin_reviews(user_id, created_at desc);

create table if not exists public.gremlin_posts (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    place_id text references public.places(place_id) on delete set null,
    visit_id uuid references public.gremlin_visits(id) on delete set null,
    body text not null default '' check (char_length(body) <= 2200),
    visibility text not null default 'public'
        check (visibility in ('public', 'friends', 'private')),
    verified_visit boolean not null default false,
    status text not null default 'published'
        check (status in ('published', 'hidden', 'removed')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists gremlin_posts_feed_idx
    on public.gremlin_posts(created_at desc) where status = 'published';
create index if not exists gremlin_posts_user_idx
    on public.gremlin_posts(user_id, created_at desc);

create table if not exists public.gremlin_post_media (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.gremlin_posts(id) on delete cascade,
    storage_path text not null unique,
    media_type text not null check (media_type in ('image', 'video')),
    width integer,
    height integer,
    duration_ms bigint,
    sort_order integer not null default 0,
    created_at timestamptz not null default now()
);

create table if not exists public.gremlin_post_likes (
    post_id uuid not null references public.gremlin_posts(id) on delete cascade,
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (post_id, user_id)
);

create table if not exists public.gremlin_post_comments (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.gremlin_posts(id) on delete cascade,
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    body text not null check (char_length(body) between 1 and 1000),
    status text not null default 'published'
        check (status in ('published', 'hidden', 'removed')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists gremlin_comments_post_idx
    on public.gremlin_post_comments(post_id, created_at);

create table if not exists public.gremlin_follows (
    follower_id text not null references public.social_profiles(user_id) on delete cascade,
    followed_id text not null references public.social_profiles(user_id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (follower_id, followed_id),
    check (follower_id <> followed_id)
);

create index if not exists gremlin_follows_followed_idx
    on public.gremlin_follows(followed_id, created_at desc);

create table if not exists public.gremlin_lists (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.social_profiles(user_id) on delete cascade,
    name text not null check (char_length(name) between 1 and 80),
    description text not null default '' check (char_length(description) <= 300),
    visibility text not null default 'private'
        check (visibility in ('public', 'friends', 'private')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists gremlin_lists_user_idx
    on public.gremlin_lists(user_id, updated_at desc);

create table if not exists public.gremlin_list_places (
    list_id uuid not null references public.gremlin_lists(id) on delete cascade,
    place_id text not null references public.places(place_id) on delete cascade,
    note text not null default '' check (char_length(note) <= 300),
    added_at timestamptz not null default now(),
    primary key (list_id, place_id)
);

do $$
begin
    if exists (
        select 1 from pg_constraint
        where conrelid = 'public.app_notifications'::regclass
          and conname = 'app_notifications_type_check'
    ) then
        alter table public.app_notifications drop constraint app_notifications_type_check;
    end if;
end $$;

alter table public.app_notifications
    add constraint app_notifications_type_check check (type in (
        'message', 'friend_request', 'friend_accepted', 'presence', 'movement',
        'follow', 'like', 'comment', 'recommendation', 'visit'
    ));

do $$
begin
    if exists (
        select 1 from pg_constraint
        where conrelid = 'public.content_reports'::regclass
          and conname = 'content_reports_content_type_check'
    ) then
        alter table public.content_reports drop constraint content_reports_content_type_check;
    end if;
end $$;

alter table public.content_reports
    add constraint content_reports_content_type_check check (content_type in (
        'user', 'message', 'story', 'event', 'post', 'comment', 'review', 'place'
    ));

alter table public.gremlin_preferences enable row level security;
alter table public.gremlin_place_details enable row level security;
alter table public.gremlin_recommendation_signals enable row level security;
alter table public.gremlin_favorites enable row level security;
alter table public.gremlin_visits enable row level security;
alter table public.gremlin_pulse_reports enable row level security;
alter table public.gremlin_reviews enable row level security;
alter table public.gremlin_posts enable row level security;
alter table public.gremlin_post_media enable row level security;
alter table public.gremlin_post_likes enable row level security;
alter table public.gremlin_post_comments enable row level security;
alter table public.gremlin_follows enable row level security;
alter table public.gremlin_lists enable row level security;
alter table public.gremlin_list_places enable row level security;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'gremlin-media',
    'gremlin-media',
    false,
    52428800,
    array['image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'video/webm']
)
on conflict (id) do update set
    public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

create or replace function public.gremlin_mark_verified_content()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    new.verified_visit := exists (
        select 1
        from public.gremlin_visits visit
        where visit.id = new.visit_id
          and visit.user_id = new.user_id
          and (new.place_id is null or visit.place_id = new.place_id)
          and visit.confirmed_at is not null
    );
    return new;
end;
$$;

drop trigger if exists gremlin_reviews_verified_visit on public.gremlin_reviews;
create trigger gremlin_reviews_verified_visit
before insert or update of visit_id on public.gremlin_reviews
for each row execute function public.gremlin_mark_verified_content();

drop trigger if exists gremlin_posts_verified_visit on public.gremlin_posts;
create trigger gremlin_posts_verified_visit
before insert or update of visit_id on public.gremlin_posts
for each row execute function public.gremlin_mark_verified_content();

create or replace function public.gremlin_pulse_snapshot(p_place_id text)
returns table (
    movement_level integer,
    movement_label text,
    confidence text,
    updated_at timestamptz,
    evidence_count integer
)
language sql
stable
security definer
set search_path = public
as $$
with community as (
    select
        avg(report.movement_level)::numeric as average_level,
        count(*)::integer as report_count,
        max(report.reported_at) as last_report
    from public.gremlin_pulse_reports report
    where report.place_id = p_place_id
      and report.reported_at >= now() - interval '3 hours'
), live as (
    select
        case
            when movement.live_percent is null then null
            when movement.live_percent < 30 then 1
            when movement.live_percent < 55 then 2
            when movement.live_percent < 80 then 3
            else 4
        end as live_level,
        movement.fetched_at,
        movement.has_live_data
    from public.place_live_movement movement
    where movement.place_id = p_place_id
      and movement.valid_until > now()
), combined as (
    select
        case
            when live.live_level is not null and community.average_level is not null
                then round(live.live_level * 0.65 + community.average_level * 0.35)::integer
            when live.live_level is not null then live.live_level
            when community.average_level is not null then round(community.average_level)::integer
            else null
        end as level,
        community.report_count,
        greatest(live.fetched_at, community.last_report) as last_update,
        live.live_level is not null as has_live
    from community
    left join live on true
)
select
    combined.level,
    case combined.level
        when 1 then 'Tranquilo'
        when 2 then 'Começando a movimentar'
        when 3 then 'Movimentado'
        when 4 then 'Muito movimentado'
        else 'Sem dados recentes'
    end,
    case
        when combined.has_live and combined.report_count >= 3 then 'alta'
        when combined.has_live or combined.report_count >= 2 then 'média'
        else 'baixa'
    end,
    combined.last_update,
    combined.report_count + case when combined.has_live then 1 else 0 end
from combined;
$$;

revoke all on function public.gremlin_pulse_snapshot(text) from public;
grant execute on function public.gremlin_pulse_snapshot(text) to service_role;
