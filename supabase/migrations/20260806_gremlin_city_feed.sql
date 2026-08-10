-- Shared hybrid city feed. Automatic items are generated once per city and
-- three-hour period; they never impersonate a person or manufacture activity.

create table if not exists public.gremlin_city_feed_batches (
    id uuid primary key default gen_random_uuid(),
    city_key text not null,
    period_start timestamptz not null,
    period_end timestamptz not null,
    generated_at timestamptz not null default now(),
    item_count integer not null default 0 check (item_count >= 0),
    generation_version integer not null default 1,
    unique (city_key, period_start)
);

create index if not exists gremlin_city_feed_batches_current_idx
    on public.gremlin_city_feed_batches(city_key, period_end desc);

create table if not exists public.gremlin_city_feed_items (
    id uuid primary key default gen_random_uuid(),
    batch_id uuid not null references public.gremlin_city_feed_batches(id) on delete cascade,
    place_id text not null references public.places(place_id) on delete cascade,
    item_kind text not null check (item_kind in (
        'live_movement', 'estimated_movement', 'open_relevant',
        'new_approved', 'know_place', 'official_update'
    )),
    source_label text not null check (source_label in (
        'Atualização do Gremlin', 'Movimento ao vivo', 'Movimento estimado',
        'Atualização oficial do local'
    )),
    title text not null,
    body text not null,
    rank_score numeric(8,3) not null default 0,
    metadata jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default now(),
    unique (batch_id, place_id)
);

create index if not exists gremlin_city_feed_items_batch_rank_idx
    on public.gremlin_city_feed_items(batch_id, rank_score desc, created_at desc);

alter table public.gremlin_city_feed_batches enable row level security;
alter table public.gremlin_city_feed_items enable row level security;
revoke all on public.gremlin_city_feed_batches from public, anon, authenticated;
revoke all on public.gremlin_city_feed_items from public, anon, authenticated;
grant select, insert, update on public.gremlin_city_feed_batches to service_role;
grant select, insert, update on public.gremlin_city_feed_items to service_role;

create or replace function public.gremlin_ensure_city_feed_batch(p_city_key text)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    normalized_city text := nullif(trim(coalesce(p_city_key, '')), '');
    current_period timestamptz := to_timestamp(
        floor(extract(epoch from now()) / 10800) * 10800
    );
    selected_batch uuid;
    inserted_count integer;
begin
    if normalized_city is null then
        raise exception 'city_key_required';
    end if;

    insert into public.gremlin_city_feed_batches (
        city_key, period_start, period_end, generation_version
    ) values (
        normalized_city, current_period, current_period + interval '3 hours', 1
    )
    on conflict (city_key, period_start) do nothing;

    select batch.id into selected_batch
    from public.gremlin_city_feed_batches batch
    where batch.city_key = normalized_city
      and batch.period_start = current_period;

    -- An advisory lock makes the first request the sole generator for this
    -- city/period while later users reuse exactly the same automatic base.
    perform pg_advisory_xact_lock(hashtext('gremlin_feed:' || normalized_city || ':' || current_period::text));

    if not exists (
        select 1 from public.gremlin_city_feed_items item
        where item.batch_id = selected_batch
    ) then
        insert into public.gremlin_city_feed_items (
            batch_id, place_id, item_kind, source_label, title, body,
            rank_score, metadata
        )
        with eligible as (
            select
                catalog.place_id,
                place.name,
                catalog.category_name,
                catalog.quality_score,
                catalog.approved_at,
                coalesce(
                    (place.current_opening_hours->>'openNow')::boolean,
                    place.open_now,
                    false
                ) as open_now,
                pulse.movement_level,
                pulse.movement_label,
                pulse.signal_type,
                pulse.source_label as movement_source,
                pulse.confidence,
                pulse.updated_at as movement_updated_at,
                pulse.evidence_count,
                pulse.live_percent,
                pulse.estimated_percent,
                (
                    select count(*)::integer
                    from public.gremlin_place_media_assets media
                    where media.place_id = catalog.place_id
                      and media.validation_state = 'valid'
                      and coalesce(media.public_url, '') <> ''
                ) as valid_media_count
            from public.gremlin_place_catalog catalog
            join public.places place on place.place_id = catalog.place_id
            left join lateral public.gremlin_pulse_snapshot(catalog.place_id) pulse on true
            where catalog.city_key = normalized_city
              and catalog.state = 'approved'
              and catalog.valid_media_count > 0
              and public.gremlin_place_is_eligible(catalog.place_id)
        ), classified as (
            select eligible.*,
                case
                    when signal_type = 'live' and movement_level >= 2 then 'live_movement'
                    when signal_type = 'estimated' and movement_level >= 2 then 'estimated_movement'
                    when valid_media_count >= 3 then 'know_place'
                    when approved_at >= now() - interval '30 days' then 'new_approved'
                    else 'open_relevant'
                end as item_kind,
                case
                    when signal_type = 'live' and movement_level >= 2 then 'Movimento ao vivo'
                    when signal_type = 'estimated' and movement_level >= 2 then 'Movimento estimado'
                    else 'Atualização do Gremlin'
                end as source_label,
                case
                    when signal_type = 'live' and movement_level >= 2 then movement_label
                    when signal_type = 'estimated' and movement_level >= 2 then movement_label
                    when valid_media_count >= 3 then 'Conheça este lugar'
                    when approved_at >= now() - interval '30 days' then 'Novidade aprovada na cidade'
                    else case when open_now then 'Aberto e relevante agora' else 'Vale conhecer' end
                end as title,
                case
                    when signal_type in ('live', 'estimated') and movement_level >= 2
                        then name || ' está entre as opções relevantes para este momento.'
                    when valid_media_count >= 3
                        then name || ' tem uma galeria validada para você conhecer o ambiente.'
                    when approved_at >= now() - interval '30 days'
                        then name || ' passou pela análise de qualidade do Gremlin recentemente.'
                    else name || ' combina qualidade, funcionamento e relevância na cidade.'
                end as body,
                quality_score
                  + case when signal_type = 'live' then 30 when signal_type = 'estimated' then 18 else 0 end
                  + case when movement_level >= 3 then 12 when movement_level = 2 then 6 else 0 end
                  + case when open_now then 8 else 0 end
                  + case when valid_media_count >= 3 then 5 else 0 end as rank_score
            from eligible
            where open_now
               or signal_type in ('live', 'estimated')
               or approved_at >= now() - interval '30 days'
        ), ranked as (
            select classified.*,
                   row_number() over (
                       partition by item_kind
                       order by rank_score desc, place_id
                   ) as kind_rank
            from classified
        )
        select
            selected_batch,
            place_id,
            item_kind,
            source_label,
            title,
            body,
            rank_score,
            jsonb_strip_nulls(jsonb_build_object(
                'category', category_name,
                'open_now', open_now,
                'movement_level', movement_level,
                'movement_label', movement_label,
                'movement_source', movement_source,
                'confidence', confidence,
                'movement_updated_at', movement_updated_at,
                'evidence_count', evidence_count,
                'live_percent', live_percent,
                'estimated_percent', estimated_percent,
                'valid_media_count', valid_media_count
            ))
        from ranked
        where kind_rank <= case item_kind
            when 'live_movement' then 5
            when 'estimated_movement' then 5
            when 'know_place' then 4
            when 'new_approved' then 4
            else 8
        end
        order by rank_score desc, place_id;

        get diagnostics inserted_count = row_count;
        update public.gremlin_city_feed_batches
        set item_count = inserted_count,
            generated_at = now()
        where id = selected_batch;
    end if;

    return selected_batch;
end;
$$;

revoke all on function public.gremlin_ensure_city_feed_batch(text) from public, anon, authenticated;
grant execute on function public.gremlin_ensure_city_feed_batch(text) to service_role;
