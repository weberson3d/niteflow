alter table public.verified_place_presence
  add column if not exists outside_misses integer not null default 0,
  add column if not exists outside_since timestamptz;

alter table public.verified_place_presence
  drop constraint if exists verified_place_presence_outside_misses_check;

alter table public.verified_place_presence
  add constraint verified_place_presence_outside_misses_check
  check (outside_misses between 0 and 3);
