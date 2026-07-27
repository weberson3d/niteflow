-- A descoberta do Google ocorre sob demanda e cada área permanece válida por
-- 30 dias. Falhas usam espera progressiva sem apagar os lugares já salvos.

alter table public.area_cache
    add column if not exists failure_count integer not null default 0,
    add column if not exists next_retry_at timestamptz;

create or replace function public.claim_area_mapping(
    p_area_key text,
    p_center_lat double precision,
    p_center_lng double precision,
    p_radius_m integer default 2000
) returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
    claimed boolean;
begin
    insert into public.area_cache(area_key, center_lat, center_lng, radius_m, status)
    values (p_area_key, p_center_lat, p_center_lng, p_radius_m, 'mapping')
    on conflict (area_key) do nothing
    returning true into claimed;

    if coalesce(claimed, false) then
        return true;
    end if;

    -- O UPDATE condicional funciona também como trava: somente um cliente
    -- consegue assumir uma área vencida, com falha liberada ou abandonada.
    update public.area_cache
       set status = 'mapping',
           center_lat = p_center_lat,
           center_lng = p_center_lng,
           radius_m = p_radius_m,
           claimed_at = now(),
           last_error = null,
           next_retry_at = null
     where area_key = p_area_key
       and (
           (status = 'mapped' and coalesce(mapped_at, claimed_at) <= now() - interval '30 days')
           or (status = 'mapping' and claimed_at <= now() - interval '10 minutes')
           or (status = 'failed' and coalesce(next_retry_at, claimed_at) <= now())
       )
    returning true into claimed;

    return coalesce(claimed, false);
end;
$$;

create or replace function public.complete_area_mapping(
    p_area_key text,
    p_places_count integer
) returns void
language sql
security definer
set search_path = public
as $$
    update public.area_cache
       set status = 'mapped',
           places_count = greatest(p_places_count, 0),
           mapped_at = now(),
           last_error = null,
           failure_count = 0,
           next_retry_at = null
     where area_key = p_area_key;
$$;

create or replace function public.fail_area_mapping(
    p_area_key text,
    p_error text
) returns void
language sql
security definer
set search_path = public
as $$
    update public.area_cache
       set status = 'failed',
           last_error = left(coalesce(p_error, 'unknown error'), 1000),
           failure_count = failure_count + 1,
           next_retry_at = now() + make_interval(
               mins => least(1440, (15 * power(2, least(failure_count, 6)))::integer)
           )
     where area_key = p_area_key;
$$;

grant execute on function public.claim_area_mapping(text, double precision, double precision, integer)
    to anon, authenticated;
grant execute on function public.complete_area_mapping(text, integer)
    to anon, authenticated;
grant execute on function public.fail_area_mapping(text, text)
    to anon, authenticated;
