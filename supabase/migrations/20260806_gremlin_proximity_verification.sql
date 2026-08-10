-- The original shared trigger only trusted an owned visit. Posts may also be
-- verified by the server-side 250 m proximity check recorded on the row.

create or replace function public.gremlin_mark_verified_content()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    new.verified_visit := exists (
        select 1
        from public.gremlin_visits visit
        where visit.id = new.visit_id
          and visit.user_id = new.user_id
          and (new.place_id is null or visit.place_id = new.place_id)
          and visit.confirmed_at is not null
    ) or coalesce((to_jsonb(new)->>'proximity_confirmed')::boolean, false);
    return new;
end;
$$;
