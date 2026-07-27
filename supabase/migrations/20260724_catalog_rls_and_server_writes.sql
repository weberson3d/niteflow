-- Catálogo: qualquer pessoa pode ler, mas somente Edge Functions (service_role) gravam.
alter table public.places enable row level security;
alter table public.place_types enable row level security;
alter table public.place_photos enable row level security;
alter table public.area_cache enable row level security;

revoke all on public.places, public.place_types, public.place_photos, public.area_cache from anon, authenticated;
grant select on public.places, public.place_types, public.place_photos to anon, authenticated;

drop policy if exists catalog_places_read on public.places;
create policy catalog_places_read on public.places for select to anon, authenticated using (true);
drop policy if exists catalog_place_types_read on public.place_types;
create policy catalog_place_types_read on public.place_types for select to anon, authenticated using (true);
drop policy if exists catalog_place_photos_read on public.place_photos;
create policy catalog_place_photos_read on public.place_photos for select to anon, authenticated using (true);

-- O cache de área e suas ligações são internos ao catálogo.
revoke all on public.area_place_links, public.api_call_logs from anon, authenticated;
drop policy if exists area_place_links_write on public.area_place_links;
drop policy if exists api_call_logs_write on public.api_call_logs;

-- Movimento pode ser lido pelo app; escrita é exclusivamente da função protegida.
revoke insert, update, delete on public.place_live_movement from anon, authenticated;
drop policy if exists place_live_movement_write on public.place_live_movement;
drop policy if exists place_live_movement_public_read on public.place_live_movement;
create policy place_live_movement_public_read on public.place_live_movement for select to anon, authenticated using (true);

-- RPCs de administração/mapeamento não podem mais ser chamados pelo APK.
revoke execute on function public.claim_area_mapping(text, double precision, double precision, integer) from public, anon, authenticated;
revoke execute on function public.complete_area_mapping(text, integer) from public, anon, authenticated;
revoke execute on function public.fail_area_mapping(text, text) from public, anon, authenticated;
revoke execute on function public.retry_area_mapping(text) from public, anon, authenticated;
revoke execute on function public.delete_area_cascade(text) from public, anon, authenticated;
