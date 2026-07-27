-- Os buckets são públicos para servir URLs de imagens, mas não precisam permitir
-- que clientes enumerem todos os objetos. URLs públicas continuam funcionando.
drop policy if exists "niteflow read place photos" on storage.objects;
drop policy if exists "dashboard anon read marker story objects" on storage.objects;
drop policy if exists "profile_images_public_select" on storage.objects;

-- Uploads do catálogo são feitos apenas pela Edge Function com service_role.
drop policy if exists "niteflow insert place photos" on storage.objects;
drop policy if exists "niteflow update place photos" on storage.objects;
drop policy if exists "dashboard anon write marker story objects" on storage.objects;
