-- Configurações administrativas nunca são expostas diretamente ao APK.
-- Leitura e escrita passam pela Edge Function developer-api autenticada.
create table if not exists public.app_runtime_settings (
  key text primary key,
  bool_value boolean,
  updated_by text,
  updated_at timestamptz not null default now()
);

alter table public.app_runtime_settings enable row level security;
revoke all on public.app_runtime_settings from anon, authenticated;

insert into public.app_runtime_settings(key, bool_value)
values ('outscraper_calls_enabled', true)
on conflict (key) do nothing;
