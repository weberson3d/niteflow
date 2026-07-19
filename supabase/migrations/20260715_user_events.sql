create table if not exists public.user_friendships (
  user_id text not null,
  friend_id text not null,
  accepted_at timestamptz not null default now(),
  primary key (user_id, friend_id),
  check (user_id <> friend_id)
);

create table if not exists public.user_events (
  id uuid primary key default gen_random_uuid(),
  creator_id text not null,
  creator_name text not null,
  title text not null check (char_length(title) between 1 and 80),
  note text not null default '' check (char_length(note) <= 500),
  visibility text not null check (visibility in ('public', 'private')),
  latitude double precision not null check (latitude between -90 and 90),
  longitude double precision not null check (longitude between -180 and 180),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null,
  check (expires_at > created_at),
  check (expires_at <= created_at + interval '24 hours 1 minute')
);

create index if not exists user_events_active_idx on public.user_events (expires_at);
create index if not exists user_events_creator_idx on public.user_events (creator_id);

create table if not exists public.event_stories (
  id uuid primary key default gen_random_uuid(),
  event_id uuid not null references public.user_events(id) on delete cascade,
  author_id text not null,
  author_name text not null,
  image_path text not null,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '24 hours'),
  check (expires_at <= created_at + interval '24 hours 1 minute')
);

create index if not exists event_stories_active_idx on public.event_stories (event_id, expires_at);

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('event-stories', 'event-stories', false, 8388608, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do update set
  public = excluded.public,
  file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

alter table public.user_friendships enable row level security;
alter table public.user_events enable row level security;
alter table public.event_stories enable row level security;

-- These tables are intentionally accessed only by the event-api Edge Function,
-- which validates the Firebase ID token and uses the service role. No anon policy.
revoke all on public.user_friendships from anon, authenticated;
revoke all on public.user_events from anon, authenticated;
revoke all on public.event_stories from anon, authenticated;
