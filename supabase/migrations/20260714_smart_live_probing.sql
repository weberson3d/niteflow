-- Preserva o histórico de que um lugar já forneceu movimento ao vivo mesmo
-- quando uma consulta posterior não trouxer o bloco live.
alter table public.place_live_movement
    add column if not exists last_live_at timestamptz,
    add column if not exists ever_had_live boolean not null default false,
    add column if not exists total_probe_attempts integer not null default 0,
    add column if not exists total_live_checks integer not null default 0,
    add column if not exists probe_stage text not null default 'discovery',
    add column if not exists stage_misses integer not null default 0,
    add column if not exists stage_started_at timestamptz not null default now(),
    add column if not exists discovery_days_checked integer not null default 0,
    add column if not exists last_discovery_date date,
    add column if not exists last_historical_percent integer,
    add column if not exists last_probe_had_historical_movement boolean;

alter table public.place_live_movement
    drop constraint if exists place_live_movement_historical_percent_check;
alter table public.place_live_movement
    add constraint place_live_movement_historical_percent_check
    check (last_historical_percent between 0 and 100);

alter table public.place_live_movement
    drop constraint if exists place_live_movement_probe_stage_check;
alter table public.place_live_movement
    add constraint place_live_movement_probe_stage_check
    check (probe_stage in ('trusted', 'discovery', 'weekly_twice', 'weekly_once', 'monthly'));

update public.place_live_movement
   set last_live_at = fetched_at,
       ever_had_live = true,
       probe_stage = 'trusted',
       stage_misses = 0,
       discovery_days_checked = 0,
       last_discovery_date = null,
       total_live_checks = greatest(total_live_checks, 1),
       total_probe_attempts = greatest(total_probe_attempts, no_live_attempts + 1)
 where has_live_data = true
   and fetched_at is not null;

-- O histórico anterior aos logs atuais já foi confirmado pelo usuário.
-- Não inventa uma data de live: registra somente o fato permanente.
update public.place_live_movement
   set ever_had_live = true,
       probe_stage = 'trusted',
       stage_misses = 0,
       discovery_days_checked = 0,
       last_discovery_date = null,
       no_live_until = null,
       total_live_checks = greatest(total_live_checks, 1)
 where place_id = 'ChIJIaY5oxxR3ZIRcRLfKHx4a0U'; -- Varanda's restaurante & pizzaria

-- Remove os bloqueios legados de 24 h. O escalonamento passa a ser controlado
-- exclusivamente por next_attempt_at + probe_stage.
update public.place_live_movement
   set no_live_until = null,
       total_probe_attempts = greatest(total_probe_attempts, no_live_attempts),
       stage_misses = case when ever_had_live then 0 else stage_misses end,
       -- As tentativas antigas não guardavam a data individual. Zera a
       -- descoberta para não fingir que ocorreram em dias diferentes.
       discovery_days_checked = case when ever_had_live then 0 else 0 end,
       last_discovery_date = null;

create index if not exists place_live_movement_last_live_idx
    on public.place_live_movement(last_live_at desc)
    where last_live_at is not null;
