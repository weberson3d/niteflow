-- Anonymous encounters remain private, expire after 24 hours and can be
-- promoted into the regular friend conversation when both users connect.
alter table public.social_profiles
  add column if not exists gender text not null default 'unspecified'
  check (gender in ('male', 'female', 'other', 'unspecified'));

alter table public.anonymous_direct_messages
  add column if not exists expires_at timestamptz not null default (now() + interval '24 hours');

alter table public.friend_messages
  add column if not exists source_anonymous_id uuid unique;

create index if not exists anonymous_direct_messages_active_pair_idx
  on public.anonymous_direct_messages (sender_id, recipient_id, created_at)
  where expires_at > created_at;
