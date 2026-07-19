-- Presence is server-owned. The Android client never reads or writes these
-- tables directly; presence-api authenticates Firebase and uses service_role.
drop table if exists public.anonymous_direct_messages cascade;
drop table if exists public.place_chat_messages cascade;
drop table if exists public.verified_place_presence cascade;

create table public.verified_place_presence (
  user_id text primary key,
  place_id text not null references public.places(place_id) on delete cascade,
  alias_id uuid not null unique default gen_random_uuid(),
  verified_at timestamptz not null default now(),
  last_verified_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '2 minutes'),
  accuracy_m double precision not null check (accuracy_m between 0 and 100),
  distance_m double precision not null check (distance_m >= 0),
  outside_misses integer not null default 0 check (outside_misses between 0 and 3),
  outside_since timestamptz
);

create index verified_place_presence_place_idx
  on public.verified_place_presence (place_id, expires_at desc);

create table public.place_chat_messages (
  id uuid primary key default gen_random_uuid(),
  place_id text not null references public.places(place_id) on delete cascade,
  sender_id text not null,
  body text not null check (char_length(body) between 1 and 1000),
  created_at timestamptz not null default now()
);

create index place_chat_messages_recent_idx
  on public.place_chat_messages (place_id, created_at desc);

create table public.anonymous_direct_messages (
  id uuid primary key default gen_random_uuid(),
  place_id text not null references public.places(place_id) on delete cascade,
  sender_id text not null,
  recipient_id text not null,
  body text not null check (char_length(body) between 1 and 1000),
  created_at timestamptz not null default now(),
  check (sender_id <> recipient_id)
);

create index anonymous_direct_messages_pair_idx
  on public.anonymous_direct_messages (place_id, sender_id, recipient_id, created_at desc);

alter table public.verified_place_presence enable row level security;
alter table public.place_chat_messages enable row level security;
alter table public.anonymous_direct_messages enable row level security;

revoke all on public.verified_place_presence from anon, authenticated;
revoke all on public.place_chat_messages from anon, authenticated;
revoke all on public.anonymous_direct_messages from anon, authenticated;

-- Retire the old, spoofable REST surface if it exists.
do $$
begin
  if to_regclass('public.user_presence') is not null then
    execute 'alter table public.user_presence enable row level security';
    execute 'revoke all on public.user_presence from anon, authenticated';
    execute 'drop policy if exists presence_read_all on public.user_presence';
    execute 'drop policy if exists presence_insert on public.user_presence';
    execute 'drop policy if exists presence_update on public.user_presence';
    execute 'drop policy if exists presence_delete on public.user_presence';
  end if;
end $$;
