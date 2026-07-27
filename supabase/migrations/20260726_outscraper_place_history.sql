-- Histórico administrativo agregado. O APK comum não recebe acesso direto;
-- somente a developer-api, usando service_role, pode executar esta função.
create or replace function public.get_outscraper_place_history(p_limit integer default 25)
returns table (
  place_id text,
  place_name text,
  query_count bigint,
  last_queried_at timestamptz,
  last_status text,
  ever_had_live boolean,
  last_live_at timestamptz,
  outscraper_disabled boolean
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
  with call_totals as (
    select
      logs.place_id,
      count(*)::bigint as query_count,
      max(logs.created_at) as last_queried_at,
      bool_or(logs.status = 'success') as logged_live
    from public.api_call_logs logs
    where logs.provider = 'outscraper'
      and logs.place_id is not null
      and btrim(logs.place_id) <> ''
    group by logs.place_id
  ),
  latest_call as (
    select distinct on (logs.place_id)
      logs.place_id,
      logs.status
    from public.api_call_logs logs
    where logs.provider = 'outscraper'
      and logs.place_id is not null
      and btrim(logs.place_id) <> ''
    order by logs.place_id, logs.created_at desc, logs.id desc
  )
  select
    totals.place_id,
    coalesce(nullif(place.name, ''), totals.place_id) as place_name,
    totals.query_count,
    totals.last_queried_at,
    latest.status as last_status,
    (coalesce(movement.ever_had_live, false) or totals.logged_live) as ever_had_live,
    movement.last_live_at,
    coalesce(movement.outscraper_disabled, false) as outscraper_disabled
  from call_totals totals
  join latest_call latest on latest.place_id = totals.place_id
  left join public.places place on place.place_id = totals.place_id
  left join public.place_live_movement movement on movement.place_id = totals.place_id
  order by totals.last_queried_at desc
  limit least(greatest(coalesce(p_limit, 25), 1), 100);
$$;

revoke all on function public.get_outscraper_place_history(integer) from public, anon, authenticated;
grant execute on function public.get_outscraper_place_history(integer) to service_role;
