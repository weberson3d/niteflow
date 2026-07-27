-- Mantém a relação real muitos-para-muitos entre pesquisas de área e lugares.
-- Áreas de 2 km se sobrepõem; source_area_key sozinho transfere um lugar para
-- a pesquisa mais recente e torna contagens/exclusões imprecisas.

create table if not exists public.area_place_links (
    area_key text not null
        references public.area_cache(area_key) on delete cascade,
    place_id text not null
        references public.places(place_id) on delete cascade,
    discovered_at timestamptz not null default now(),
    primary key (area_key, place_id)
);

create index if not exists area_place_links_place_idx
    on public.area_place_links(place_id);

insert into public.area_place_links(area_key, place_id)
select source_area_key, place_id
  from public.places
 where source_area_key is not null
on conflict (area_key, place_id) do nothing;

alter table public.area_place_links enable row level security;

drop policy if exists area_place_links_read on public.area_place_links;
create policy area_place_links_read
    on public.area_place_links for select
    to anon, authenticated
    using (true);

drop policy if exists area_place_links_write on public.area_place_links;
create policy area_place_links_write
    on public.area_place_links for insert
    to anon, authenticated
    with check (true);

grant select, insert on public.area_place_links to anon, authenticated;

-- A contagem continua representando exatamente quantos lugares a pesquisa mais
-- recente retornou. A tabela de vínculos resolve compartilhamento e exclusão.
create or replace function public.complete_area_mapping(
    p_area_key text,
    p_places_count integer
) returns void
language sql
security definer
set search_path = public
as $$
    update public.area_cache
       set status = 'mapped',
           places_count = greatest(p_places_count, 0),
           mapped_at = now(),
           last_error = null,
           failure_count = 0,
           next_retry_at = null
     where area_key = p_area_key;
$$;

-- Exclui a área e somente os lugares que não são compartilhados com outra
-- pesquisa. As FKs com cascade cuidam de stories/presenças; as exclusões
-- explícitas mantêm compatibilidade com tabelas antigas sem cascade.
create or replace function public.delete_area_cascade(p_area_key text)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    linked_place_ids text[];
    orphan_place_ids text[];
    deleted_count integer := 0;
begin
    select coalesce(array_agg(distinct place_id), array[]::text[])
      into linked_place_ids
      from (
          select place_id
            from public.area_place_links
           where area_key = p_area_key
          union all
          select place_id
            from public.places
           where source_area_key = p_area_key
      ) linked;

    delete from public.area_cache where area_key = p_area_key;

    select coalesce(array_agg(candidate), array[]::text[])
      into orphan_place_ids
      from unnest(linked_place_ids) as candidates(candidate)
     where not exists (
         select 1
           from public.area_place_links remaining
          where remaining.place_id = candidate
     );

    delete from public.place_live_movement
     where place_id = any(orphan_place_ids);
    delete from public.place_photos
     where place_id = any(orphan_place_ids);
    delete from public.place_types
     where place_id = any(orphan_place_ids);
    delete from public.user_presence
     where place_id = any(orphan_place_ids);
    delete from public.places
     where place_id = any(orphan_place_ids);

    get diagnostics deleted_count = row_count;
    return deleted_count;
end;
$$;

grant execute on function public.complete_area_mapping(text, integer)
    to anon, authenticated;
grant execute on function public.delete_area_cascade(text)
    to anon, authenticated;
