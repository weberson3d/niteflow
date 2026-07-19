create table if not exists public.app_notifications (
  id uuid primary key default gen_random_uuid(),
  recipient_id text not null,
  type text not null check (type in ('message','friend_request','friend_accepted','presence','movement')),
  title text not null,
  body text not null,
  data jsonb not null default '{}'::jsonb,
  dedupe_key text,
  read_at timestamptz,
  delivered_at timestamptz,
  archived_at timestamptz,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '30 days')
);
create unique index if not exists app_notifications_dedupe_idx on public.app_notifications(recipient_id,dedupe_key) where dedupe_key is not null;
create index if not exists app_notifications_inbox_idx on public.app_notifications(recipient_id,delivered_at,created_at desc);
alter table public.app_notifications enable row level security;
revoke all on public.app_notifications from anon, authenticated;
