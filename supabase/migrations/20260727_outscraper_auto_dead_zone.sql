-- Lugares que nunca retornaram movimento ao vivo podem gerar no máximo duas
-- respostas vazias por dia. Na décima resposta HTTP 200 vazia, o lugar entra
-- automaticamente na zona morta.

create index if not exists api_call_logs_outscraper_empty_place_created_idx
  on public.api_call_logs (place_id, created_at desc)
  where provider = 'outscraper'
    and status = 'empty'
    and http_status = 200
    and place_id is not null;

create or replace function public.apply_outscraper_empty_policy()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_empty_total integer;
  v_empty_today integer;
  v_ever_live boolean;
  v_next_local_day timestamptz;
begin
  if new.provider <> 'outscraper'
     or new.status <> 'empty'
     or new.http_status is distinct from 200
     or new.place_id is null
     or btrim(new.place_id) = '' then
    return new;
  end if;

  select
    coalesce(movement.ever_had_live, false)
      or coalesce(movement.has_live_data, false)
      or exists (
        select 1
          from public.api_call_logs successful
         where successful.provider = 'outscraper'
           and successful.place_id = new.place_id
           and successful.status = 'success'
      )
    into v_ever_live
    from public.place_live_movement movement
   where movement.place_id = new.place_id;

  if coalesce(v_ever_live, false) then
    return new;
  end if;

  select count(*)::integer,
         count(*) filter (
           where created_at >= (
             date_trunc('day', now() at time zone 'America/Fortaleza')
             at time zone 'America/Fortaleza'
           )
         )::integer
    into v_empty_total, v_empty_today
    from public.api_call_logs
   where provider = 'outscraper'
     and place_id = new.place_id
     and status = 'empty'
     and http_status = 200;

  v_next_local_day := (
    date_trunc('day', now() at time zone 'America/Fortaleza') + interval '1 day'
  ) at time zone 'America/Fortaleza';

  update public.place_live_movement
     set no_live_attempts = v_empty_total,
         total_probe_attempts = greatest(total_probe_attempts, v_empty_total),
         next_attempt_at = case
           when v_empty_total >= 10 then null
           when v_empty_today >= 2 then v_next_local_day
           else next_attempt_at
         end,
         outscraper_disabled = v_empty_total >= 10,
         outscraper_disabled_at = case
           when v_empty_total >= 10 then coalesce(outscraper_disabled_at, now())
           else outscraper_disabled_at
         end,
         outscraper_disabled_reason = case
           when v_empty_total >= 10 then 'auto_10_http_200_empty'
           else outscraper_disabled_reason
         end,
         updated_at = now()
   where place_id = new.place_id;

  return new;
end;
$$;

drop trigger if exists api_call_logs_outscraper_empty_policy
  on public.api_call_logs;
create trigger api_call_logs_outscraper_empty_policy
after insert on public.api_call_logs
for each row
execute function public.apply_outscraper_empty_policy();

-- Aplica a mesma regra aos registros anteriores, sem contar falhas HTTP e sem
-- bloquear locais que já retornaram movimento ao vivo alguma vez.
with empty_totals as (
  select logs.place_id, count(*)::integer as empty_total
    from public.api_call_logs logs
   where logs.provider = 'outscraper'
     and logs.status = 'empty'
     and logs.http_status = 200
     and logs.place_id is not null
   group by logs.place_id
),
eligible as (
  select totals.place_id, totals.empty_total
    from empty_totals totals
    join public.place_live_movement movement
      on movement.place_id = totals.place_id
   where not coalesce(movement.ever_had_live, false)
     and not coalesce(movement.has_live_data, false)
     and not exists (
       select 1
         from public.api_call_logs successful
        where successful.provider = 'outscraper'
          and successful.place_id = totals.place_id
          and successful.status = 'success'
     )
)
update public.place_live_movement movement
   set no_live_attempts = eligible.empty_total,
       total_probe_attempts = greatest(movement.total_probe_attempts, eligible.empty_total),
       outscraper_disabled = eligible.empty_total >= 10,
       outscraper_disabled_at = case
         when eligible.empty_total >= 10
           then coalesce(movement.outscraper_disabled_at, now())
         else movement.outscraper_disabled_at
       end,
       outscraper_disabled_reason = case
         when eligible.empty_total >= 10 then 'auto_10_http_200_empty'
         else movement.outscraper_disabled_reason
       end,
       next_attempt_at = case
         when eligible.empty_total >= 10 then null
         else movement.next_attempt_at
       end,
       updated_at = now()
  from eligible
 where movement.place_id = eligible.place_id;

comment on function public.apply_outscraper_empty_policy() is
  'Conta apenas respostas Outscraper HTTP 200 vazias: limita a duas por dia e bloqueia automaticamente na décima para lugares sem histórico ao vivo.';
