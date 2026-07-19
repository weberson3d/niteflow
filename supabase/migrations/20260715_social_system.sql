create extension if not exists citext with schema extensions;

create table if not exists public.social_profiles (
  user_id text primary key,
  username extensions.citext not null unique,
  display_name text not null check (char_length(display_name) between 1 and 80),
  avatar_url text,
  bio text not null default '' check (char_length(bio) <= 160),
  searchable boolean not null default true,
  last_seen_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists social_profiles_name_search_idx
  on public.social_profiles using gin (to_tsvector('simple', display_name));

create table if not exists public.friend_requests (
  id uuid primary key default gen_random_uuid(),
  sender_id text not null references public.social_profiles(user_id) on delete cascade,
  receiver_id text not null references public.social_profiles(user_id) on delete cascade,
  status text not null default 'pending' check (status in ('pending', 'accepted', 'declined', 'cancelled')),
  created_at timestamptz not null default now(),
  responded_at timestamptz,
  check (sender_id <> receiver_id)
);

create unique index if not exists friend_requests_one_pending_pair_idx
  on public.friend_requests (least(sender_id, receiver_id), greatest(sender_id, receiver_id))
  where status = 'pending';
create index if not exists friend_requests_receiver_idx on public.friend_requests (receiver_id, status, created_at desc);
create index if not exists friend_requests_sender_idx on public.friend_requests (sender_id, status, created_at desc);

alter table public.user_friendships
  add column if not exists created_at timestamptz not null default now();
alter table public.user_friendships
  add constraint user_friendships_user_fk foreign key (user_id) references public.social_profiles(user_id) on delete cascade;
alter table public.user_friendships
  add constraint user_friendships_friend_fk foreign key (friend_id) references public.social_profiles(user_id) on delete cascade;

create table if not exists public.user_blocks (
  blocker_id text not null references public.social_profiles(user_id) on delete cascade,
  blocked_id text not null references public.social_profiles(user_id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker_id, blocked_id),
  check (blocker_id <> blocked_id)
);

create table if not exists public.friend_messages (
  id uuid primary key default gen_random_uuid(),
  sender_id text not null references public.social_profiles(user_id) on delete cascade,
  recipient_id text not null references public.social_profiles(user_id) on delete cascade,
  body text not null check (char_length(body) between 1 and 1000),
  created_at timestamptz not null default now(),
  read_at timestamptz,
  check (sender_id <> recipient_id)
);

create index if not exists friend_messages_conversation_idx on public.friend_messages (sender_id, recipient_id, created_at desc);
create index if not exists friend_messages_unread_idx on public.friend_messages (recipient_id, read_at) where read_at is null;

alter table public.social_profiles enable row level security;
alter table public.friend_requests enable row level security;
alter table public.user_blocks enable row level security;
alter table public.friend_messages enable row level security;

revoke all on public.social_profiles from anon, authenticated;
revoke all on public.friend_requests from anon, authenticated;
revoke all on public.user_blocks from anon, authenticated;
revoke all on public.friend_messages from anon, authenticated;

