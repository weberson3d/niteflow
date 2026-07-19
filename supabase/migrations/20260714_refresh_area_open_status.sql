-- open_now é um snapshot e não deve definir o estado atual do local.
-- Limpa registros legados para que nenhum outro consumidor os reutilize.
update public.places set open_now = null where open_now is not null;

-- Atualiza a área periodicamente para manter os horários regulares recentes.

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
    inserted_count integer;
    existing_status text;
    existing_claimed_at timestamptz;
    existing_mapped_at timestamptz;
begin
    insert into public.area_cache(area_key, center_lat, center_lng, radius_m, status)
    values (p_area_key, p_center_lat, p_center_lng, p_radius_m, 'mapping')
    on conflict (area_key) do nothing;

    get diagnostics inserted_count = row_count;
    if inserted_count = 1 then return true; end if;

    select status, claimed_at, mapped_at
      into existing_status, existing_claimed_at, existing_mapped_at
      from public.area_cache
     where area_key = p_area_key;

    if existing_status = 'failed'
       or (existing_status = 'mapping' and existing_claimed_at < now() - interval '10 minutes')
       or (existing_status = 'mapped' and coalesce(existing_mapped_at, existing_claimed_at) < now() - interval '45 minutes') then
        update public.area_cache
           set status = 'mapping', center_lat = p_center_lat, center_lng = p_center_lng,
               radius_m = p_radius_m, claimed_at = now(), last_error = null
         where area_key = p_area_key;
        return true;
    end if;

    return false;
end;
$$;
