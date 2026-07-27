create table if not exists public.content_reports (
  id uuid primary key default gen_random_uuid(),
  reporter_id text not null,
  reported_user_id text,
  content_type text not null check (content_type in ('user', 'message', 'story', 'event')),
  content_id text,
  reason text not null check (char_length(reason) between 3 and 500),
  status text not null default 'open' check (status in ('open', 'reviewed', 'actioned', 'dismissed')),
  created_at timestamptz not null default now()
);
alter table public.content_reports enable row level security;
revoke all on public.content_reports from anon, authenticated;

create table if not exists public.account_deletion_requests (
  id uuid primary key default gen_random_uuid(),
  email text not null,
  created_at timestamptz not null default now(),
  status text not null default 'open' check (status in ('open', 'reviewed', 'completed'))
);
alter table public.account_deletion_requests enable row level security;
revoke all on public.account_deletion_requests from anon, authenticated;
