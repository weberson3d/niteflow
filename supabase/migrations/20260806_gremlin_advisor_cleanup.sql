-- Remove only exact duplicates confirmed through pg_policies/pg_indexes.
-- The later public-read policy and the table's unique constraint remain active.

drop policy if exists place_live_movement_read on public.place_live_movement;
drop index if exists public.place_types_place_type_uidx;
