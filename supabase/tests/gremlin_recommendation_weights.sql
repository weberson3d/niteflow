-- Default scoring profile and approved-only recommendation pool.

begin;

do $test$
declare
    weights public.gremlin_recommendation_weights%rowtype;
begin
    select * into weights
    from public.gremlin_recommendation_weights
    where profile_key = 'default';
    if weights.taste <> 25 or weights.movement <> 25 or weights.quality <> 20
       or weights.distance <> 15 or weights.time_fit <> 10 or weights.discovery <> 5 then
        raise exception 'default recommendation weights differ from product requirements';
    end if;
    if weights.taste + weights.movement + weights.quality + weights.distance + weights.time_fit + weights.discovery <> 100 then
        raise exception 'default recommendation weights do not total 100';
    end if;
    if exists (
        select 1
        from public.gremlin_catalog_candidates(-6.0634646, -49.9154622, 250, '') candidate
        left join public.gremlin_place_catalog catalog on catalog.place_id = candidate.place->>'place_id'
        where catalog.state is distinct from 'approved'
    ) then
        raise exception 'recommendation pool contains a non-approved place';
    end if;

    update public.gremlin_recommendation_weights
       set taste = 30, movement = 20, updated_at = now()
     where profile_key = 'default';
    if not exists (
        select 1 from public.gremlin_recommendation_weights
        where profile_key = 'default' and taste = 30 and movement = 20
    ) then
        raise exception 'recommendation weights are not runtime configurable';
    end if;
end
$test$;

rollback;
