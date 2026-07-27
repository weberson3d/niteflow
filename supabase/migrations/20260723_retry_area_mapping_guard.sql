-- Não interrompe uma pesquisa saudável que ainda está salvando os lugares.
-- A liberação manual atende falhas e claims sem progresso há pelo menos 2 min.
create or replace function public.retry_area_mapping(p_area_key text)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
    released boolean;
begin
    update public.area_cache
       set status = 'failed',
           claimed_at = now(),
           last_error = 'Retentativa manual solicitada',
           next_retry_at = now()
     where area_key = p_area_key
       and (
           status = 'failed'
           or (status = 'mapping' and claimed_at <= now() - interval '2 minutes')
       )
    returning true into released;

    return coalesce(released, false);
end;
$$;

grant execute on function public.retry_area_mapping(text)
    to anon, authenticated;
