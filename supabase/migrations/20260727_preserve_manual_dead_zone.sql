-- A política automática nunca pode reativar um bloqueio administrativo
-- manual caso um log seja inserido por outra rotina.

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
           when outscraper_disabled or v_empty_total >= 10 then null
           when v_empty_today >= 2 then v_next_local_day
           else next_attempt_at
         end,
         outscraper_disabled = outscraper_disabled or v_empty_total >= 10,
         outscraper_disabled_at = case
           when v_empty_total >= 10 then coalesce(outscraper_disabled_at, now())
           else outscraper_disabled_at
         end,
         outscraper_disabled_reason = case
           when outscraper_disabled then outscraper_disabled_reason
           when v_empty_total >= 10 then 'auto_10_http_200_empty'
           else outscraper_disabled_reason
         end,
         updated_at = now()
   where place_id = new.place_id;

  return new;
end;
$$;
