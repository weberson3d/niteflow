-- Compatibility guard for older provider rows where popular_times was stored
-- as a scalar/null instead of an array.

create or replace function public.gremlin_historical_percent_from_payload(
    p_payload jsonb,
    p_at timestamptz default now()
)
returns integer
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    zone_name text := nullif(trim(p_payload->>'time_zone'), '');
    local_time timestamp;
    iso_day integer;
    target_hour integer;
    day_item jsonb;
    slot_item jsonb;
    day_value text;
    slot_hour integer;
    slot_percent integer;
begin
    if p_payload is null or jsonb_typeof(p_payload->'popular_times') is distinct from 'array' then
        return null;
    end if;
    begin
        local_time := timezone(coalesce(zone_name, 'America/Fortaleza'), p_at);
    exception when invalid_parameter_value then
        local_time := timezone('America/Fortaleza', p_at);
    end;
    iso_day := extract(isodow from local_time)::integer;
    target_hour := extract(hour from local_time)::integer;

    for day_item in select value from jsonb_array_elements(p_payload->'popular_times')
    loop
        day_value := public.gremlin_fold_text(day_item->>'day');
        if not (
            (day_value ~ '^[0-9]+$' and (
                day_value::integer = iso_day
                or (day_value::integer = 0 and iso_day = 7)
            ))
            or day_value = case iso_day
                when 1 then 'monday' when 2 then 'tuesday' when 3 then 'wednesday'
                when 4 then 'thursday' when 5 then 'friday' when 6 then 'saturday'
                when 7 then 'sunday' end
            or day_value = case iso_day
                when 1 then 'segunda' when 2 then 'terca' when 3 then 'quarta'
                when 4 then 'quinta' when 5 then 'sexta' when 6 then 'sabado'
                when 7 then 'domingo' end
            or day_value = case iso_day
                when 1 then 'segunda-feira' when 2 then 'terca-feira' when 3 then 'quarta-feira'
                when 4 then 'quinta-feira' when 5 then 'sexta-feira' when 6 then 'sabado'
                when 7 then 'domingo' end
        ) then continue; end if;

        if jsonb_typeof(day_item->'popular_times') is distinct from 'array' then continue; end if;
        for slot_item in select value from jsonb_array_elements(day_item->'popular_times')
        loop
            if coalesce(slot_item->>'hour', '') !~ '^[0-9]{1,2}$'
               or coalesce(slot_item->>'percentage', '') !~ '^[0-9]{1,3}$' then
                continue;
            end if;
            slot_hour := (slot_item->>'hour')::integer;
            slot_percent := (slot_item->>'percentage')::integer;
            if slot_hour = target_hour and slot_percent between 0 and 100 then
                return slot_percent;
            end if;
        end loop;
    end loop;
    return null;
end;
$$;

revoke all on function public.gremlin_historical_percent_from_payload(jsonb, timestamptz) from public, anon, authenticated;
grant execute on function public.gremlin_historical_percent_from_payload(jsonb, timestamptz) to service_role;
