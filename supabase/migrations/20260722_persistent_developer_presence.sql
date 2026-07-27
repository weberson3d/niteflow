-- Developer presence simulations are server-authoritative and remain active
-- until the same developer explicitly stops them. Production users cannot
-- activate this path merely by discovering the Edge Function action.
create table if not exists public.app_developers (
  user_id text primary key,
  created_at timestamptz not null default now()
);

alter table public.app_developers enable row level security;
revoke all on public.app_developers from anon, authenticated;

alter table public.verified_place_presence
  add column if not exists is_simulated boolean not null default false;

create index if not exists verified_place_presence_simulated_idx
  on public.verified_place_presence (is_simulated, place_id)
  where is_simulated = true;
