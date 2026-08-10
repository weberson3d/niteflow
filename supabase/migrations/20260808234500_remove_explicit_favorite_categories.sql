-- Categories are inferred from private behavioral signals instead of being
-- declared by the user. Keep the column temporarily for installed clients,
-- but remove all values and stop using it in ranking.
update public.gremlin_preferences
set favorite_categories = '{}', updated_at = now()
where cardinality(favorite_categories) > 0;

comment on column public.gremlin_preferences.favorite_categories is
    'Deprecated: category affinity is inferred from user behavior.';
