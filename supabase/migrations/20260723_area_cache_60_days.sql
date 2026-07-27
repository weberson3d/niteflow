-- Áreas mapeadas e os lugares associados permanecem válidos por 60 dias.
-- A área só volta a ser consultada após esse prazo (ou quando houver falha
-- liberada pelo backoff), evitando buscas repetidas e custos desnecessários.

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
           (status = 'mapped' and coalesce(mapped_at, claimed_at) <= now() - interval '60 days')
           or (status = 'mapping' and claimed_at <= now() - interval '10 minutes')
           or (status = 'failed' and coalesce(next_retry_at, claimed_at) <= now())
       )
    returning true into claimed;

    return coalesce(claimed, false);
end;
$$;

grant execute on function public.claim_area_mapping(text, double precision, double precision, integer)
    to anon, authenticated;
