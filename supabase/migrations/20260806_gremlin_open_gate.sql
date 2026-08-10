-- Current provider opening state takes precedence over the legacy open_now flag.

create or replace function public.gremlin_places_due_for_live(p_limit integer default 25)
returns table(place_id text)
language sql
stable
security definer
set search_path = ''
as $$
    select catalog.place_id
    from public.gremlin_place_catalog catalog
    join public.places place on place.place_id = catalog.place_id
    left join public.place_live_movement movement on movement.place_id = catalog.place_id
    where catalog.state = 'approved'
      and catalog.valid_media_count > 0
      and place.business_status = 'OPERATIONAL'
      and coalesce((catalog.approval_factors->>'movement_supported')::boolean, false)
      and coalesce(movement.outscraper_disabled, false) = false
      and coalesce(movement.next_attempt_at, '-infinity'::timestamptz) <= now()
      and coalesce((place.current_opening_hours->>'openNow')::boolean, place.open_now, false)
      and exists (
          select 1
          from public.area_place_links link
          join public.area_cache area on area.area_key = link.area_key
          where link.place_id = catalog.place_id
            and area.status = 'mapped'
            and coalesce(area.mapped_at, area.claimed_at) >= now() - interval '60 days'
      )
      and not exists (
          select 1
          from public.gremlin_provider_call_windows call
          where call.provider = 'outscraper'
            and call.operation = 'live_place'
            and call.place_id = catalog.place_id
            and call.window_start = date_trunc('hour', now())
      )
    order by
        coalesce(movement.ever_had_live, false) desc,
        catalog.quality_score desc,
        movement.fetched_at nulls first,
        catalog.place_id
    limit greatest(0, least(coalesce(p_limit, 25), 100));
$$;

revoke all on function public.gremlin_places_due_for_live(integer) from public, anon, authenticated;
grant execute on function public.gremlin_places_due_for_live(integer) to service_role;
