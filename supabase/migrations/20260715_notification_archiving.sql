alter table public.app_notifications
  add column if not exists archived_at timestamptz;
