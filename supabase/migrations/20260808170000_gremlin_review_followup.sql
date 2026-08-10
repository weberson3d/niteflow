begin;

create or replace function public.gremlin_eligible_place_ids(p_place_ids text[])
returns table(place_id text)
language sql
stable
security definer
set search_path = ''
as $$
    select candidate.place_id
    from unnest(coalesce(p_place_ids, '{}'::text[])) candidate(place_id)
    where public.gremlin_place_is_eligible(candidate.place_id)
    limit 2000;
$$;

create or replace function public.gremlin_valid_place_media(p_place_ids text[])
returns table(
    id uuid, place_id text, public_url text, media_role text,
    is_primary boolean, validated_at timestamptz
)
language sql
stable
security definer
set search_path = ''
as $$
    select media.id, media.place_id, media.public_url, media.media_role,
           media.is_primary, media.validated_at
    from public.gremlin_place_media_assets media
    join storage.objects object
      on object.bucket_id = media.storage_bucket and object.name = media.storage_path
    where media.place_id = any(coalesce(p_place_ids, '{}'::text[]))
      and media.validation_state = 'valid'
      and coalesce(media.public_url, '') <> ''
      and coalesce(nullif(object.metadata->>'mimetype', ''), media.mime_type, '') like 'image/%'
    order by media.place_id, media.is_primary desc, media.validated_at desc nulls last
    limit 1000;
$$;

revoke all on function public.gremlin_eligible_place_ids(text[]) from public, anon, authenticated;
revoke all on function public.gremlin_valid_place_media(text[]) from public, anon, authenticated;
grant execute on function public.gremlin_eligible_place_ids(text[]) to service_role;
grant execute on function public.gremlin_valid_place_media(text[]) to service_role;

do $$
declare existing_job bigint;
begin
    for existing_job in select jobid from cron.job where jobname = 'gremlin-production-reconcile'
    loop perform cron.unschedule(existing_job); end loop;
end;
$$;

select cron.schedule(
    'gremlin-production-reconcile',
    '*/15 * * * *',
    $job$
    select public.gremlin_reconcile_production_state(500);
    delete from public.gremlin_api_rate_buckets where expires_at <= now();
    $job$
);

commit;
