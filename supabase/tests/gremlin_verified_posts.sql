begin;

do $$
declare
    test_user text;
    test_place text;
    created_post uuid;
    created_media uuid;
    reservation_id uuid := gen_random_uuid();
    reservation_path text;
    moderation_state text;
    post_verified boolean;
begin
    select user_id into test_user from public.social_profiles order by created_at limit 1;
    select place_id into test_place from public.gremlin_place_catalog
    where state = 'approved' order by quality_score desc limit 1;
    if test_user is null or test_place is null then raise exception 'verified_post_test_requires_seed_data'; end if;

    insert into public.gremlin_posts (
        user_id, place_id, body, visibility, movement_level,
        verified_visit, proximity_confirmed
    ) values (
        test_user, test_place, 'transactional_verified_media_invariant',
        'private', 2, true, true
    ) returning id into created_post;

    select verified_visit into post_verified from public.gremlin_posts where id = created_post;
    if post_verified then raise exception 'client_claim_forged_verified_post'; end if;

    reservation_path := test_user || '/' || reservation_id::text || '.jpg';
    insert into public.gremlin_upload_reservations (
        id, user_id, event_id, storage_path, media_type, mime_type,
        reserved_bytes, actual_bytes, state, expires_at, uploaded_at
    ) values (
        reservation_id, test_user, gen_random_uuid()::text, reservation_path,
        'image', 'image/jpeg', 25000, 25000, 'uploaded', now() + interval '10 minutes', now()
    );

    insert into public.gremlin_post_media (
        post_id, storage_path, media_type, upload_reservation_id, sort_order
    ) values (
        created_post, reservation_path, 'image', reservation_id, 0
    ) returning id into created_media;

    select validation_state into moderation_state
    from public.gremlin_place_media_assets
    where post_media_id = created_media;
    if moderation_state is not null and moderation_state is distinct from 'needs_moderation' then
        raise exception 'verified_media_bypassed_moderation';
    end if;
end;
$$;

rollback;
