-- Keep favorite state and its recommendation signal atomic. The Edge Function
-- validates catalog eligibility before invoking this service-role-only RPC.
create or replace function public.gremlin_toggle_favorite(p_user_id text, p_place_id text)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    is_favorite boolean;
begin
    if nullif(trim(coalesce(p_user_id, '')), '') is null
       or nullif(trim(coalesce(p_place_id, '')), '') is null then
        raise exception 'invalid_favorite';
    end if;

    perform pg_advisory_xact_lock(hashtext('favorite:' || p_user_id || ':' || p_place_id));
    if exists (
        select 1 from public.gremlin_favorites
        where user_id = p_user_id and place_id = p_place_id
    ) then
        delete from public.gremlin_favorites
        where user_id = p_user_id and place_id = p_place_id;
        is_favorite := false;
    else
        insert into public.gremlin_favorites(user_id, place_id)
        values (p_user_id, p_place_id);
        is_favorite := true;
    end if;

    insert into public.gremlin_recommendation_signals(user_id, place_id, signal_type)
    values (p_user_id, p_place_id, case when is_favorite then 'favorite' else 'unfavorite' end);
    return is_favorite;
end;
$$;

revoke all on function public.gremlin_toggle_favorite(text, text) from public, anon, authenticated;
grant execute on function public.gremlin_toggle_favorite(text, text) to service_role;
