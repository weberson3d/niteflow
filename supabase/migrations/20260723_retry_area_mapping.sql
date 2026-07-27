-- Libera imediatamente uma pesquisa incompleta quando o desenvolvedor pede
-- uma retentativa. Áreas concluídas continuam protegidas pelo cache de 30 dias.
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
       and status in ('mapping', 'failed')
    returning true into released;

    return coalesce(released, false);
end;
$$;

grant execute on function public.retry_area_mapping(text)
    to anon, authenticated;
