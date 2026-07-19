create table if not exists public.place_stories (
  id uuid primary key default gen_random_uuid(),
  place_id text not null references public.places(place_id) on delete cascade,
  author_id text not null,
  image_path text not null unique,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '24 hours'),
  check (expires_at > created_at),
  check (expires_at <= created_at + interval '24 hours 1 minute')
);

create index if not exists place_stories_active_idx
  on public.place_stories (place_id, expires_at desc);

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('place-stories', 'place-stories', false, 8388608, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do update set
  public = excluded.public,
  file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

alter table public.place_stories enable row level security;
revoke all on public.place_stories from anon, authenticated;

-- Upload, listagem e URLs assinadas passam exclusivamente pela presence-api,
-- que exige uma presença válida no mesmo estabelecimento.
