alter table public.place_live_movement
  add column if not exists outscraper_disabled boolean not null default false,
  add column if not exists outscraper_disabled_at timestamptz,
  add column if not exists outscraper_disabled_reason text;

create index if not exists place_live_movement_outscraper_enabled_idx
  on public.place_live_movement (outscraper_disabled, next_attempt_at)
  where outscraper_disabled = false;

comment on column public.place_live_movement.outscraper_disabled is
  'Bloqueio administrativo permanente de novas chamadas ao vivo para este local.';
