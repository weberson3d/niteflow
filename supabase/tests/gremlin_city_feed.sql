begin;

do $$
declare
    selected_city text;
    first_batch uuid;
    second_batch uuid;
    automatic_count integer;
    test_user text;
    test_place text;
    before_posts integer;
    after_posts integer;
begin
    select city_key into selected_city
    from public.gremlin_place_catalog
    where state = 'approved'
    group by city_key
    order by count(*) desc, city_key
    limit 1;
    if selected_city is null then raise exception 'feed_test_requires_approved_city'; end if;

    first_batch := public.gremlin_ensure_city_feed_batch(selected_city);
    second_batch := public.gremlin_ensure_city_feed_batch(selected_city);
    if first_batch is distinct from second_batch then raise exception 'feed_batch_not_reused'; end if;

    select count(*) into automatic_count
    from public.gremlin_city_feed_items
    where batch_id = first_batch;
    if automatic_count < 1 then raise exception 'feed_without_automatic_base'; end if;

    if exists (
        select 1
        from public.gremlin_city_feed_items item
        where item.batch_id = first_batch
          and item.item_kind = 'know_place'
          and (
              select count(*)
              from public.gremlin_place_media_assets media
              where media.place_id = item.place_id
                and media.validation_state = 'valid'
                and coalesce(media.public_url, '') <> ''
          ) < 3
    ) then raise exception 'know_place_without_three_valid_photos'; end if;

    if exists (
        select 1 from public.gremlin_city_feed_items item
        where item.batch_id = first_batch
          and item.source_label not in (
              'Atualização do Gremlin', 'Movimento ao vivo',
              'Movimento estimado', 'Atualização oficial do local'
          )
    ) then raise exception 'automatic_content_without_explicit_source'; end if;

    -- The one-post case is transactional and rolled back: it proves that the
    -- shared automatic base remains available as community content begins.
    select user_id into test_user from public.social_profiles order by created_at limit 1;
    select place_id into test_place from public.gremlin_place_catalog
    where state = 'approved' and city_key = selected_city order by quality_score desc limit 1;
    if test_user is not null and test_place is not null then
        select count(*) into before_posts from public.gremlin_posts where status = 'published';
        insert into public.gremlin_posts (
            user_id, place_id, body, visibility, movement_level,
            verified_visit, proximity_confirmed
        ) values (
            test_user, test_place, 'transactional_feed_invariant', 'private', 2,
            false, false
        );
        select count(*) into after_posts from public.gremlin_posts where status = 'published';
        if after_posts <> before_posts + 1 then raise exception 'one_post_fixture_not_visible'; end if;
        if not exists (select 1 from public.gremlin_city_feed_items where batch_id = first_batch) then
            raise exception 'automatic_base_disappeared_with_one_post';
        end if;
    end if;
end;
$$;

rollback;
