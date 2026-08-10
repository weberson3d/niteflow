create table if not exists public.gremlin_internal_error_logs (
  id bigint generated always as identity primary key,
  operation text not null,
  error_message text not null,
  created_at timestamptz not null default now()
);

alter table public.gremlin_internal_error_logs enable row level security;
revoke all on table public.gremlin_internal_error_logs from anon, authenticated;

create index if not exists gremlin_internal_error_logs_created_at_idx
  on public.gremlin_internal_error_logs (created_at desc);
