create table if not exists public.place_live_movement (
    place_id text primary key references public.places(place_id) on delete cascade,
    live_percent integer check (live_percent between 0 and 100),
    live_payload jsonb,
    has_live_data boolean not null default false,
    is_live_open boolean,
    fetched_at timestamptz,
    valid_until timestamptz,
    next_attempt_at timestamptz,
    no_live_until timestamptz,
    wait_for_reopen boolean not null default false,
    no_live_attempts integer not null default 0,
    last_error text,
    updated_at timestamptz not null default now()
);

create index if not exists place_live_movement_valid_idx
    on public.place_live_movement(valid_until, next_attempt_at);

alter table public.place_live_movement enable row level security;
drop policy if exists place_live_movement_read on public.place_live_movement;
create policy place_live_movement_read on public.place_live_movement
    for select to anon, authenticated using (true);
drop policy if exists place_live_movement_write on public.place_live_movement;
create policy place_live_movement_write on public.place_live_movement
    for all to anon, authenticated using (true) with check (true);
