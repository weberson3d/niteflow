-- RPC para deletar uma área e todos os dados associados em cascata.
-- Uso na tela de Desenvolvedor: permite limpar áreas mapeadas e seus lugares.

CREATE OR REPLACE FUNCTION public.delete_area_cascade(p_area_key text)
RETURNS integer AS $$
DECLARE
  deleted_count integer;
BEGIN
  -- Deleta dados de live movement dos lugares da área
  DELETE FROM public.place_live_movement
  WHERE place_id IN (
    SELECT place_id FROM public.places WHERE source_area_key = p_area_key
  );

  -- Deleta fotos
  DELETE FROM public.place_photos
  WHERE place_id IN (
    SELECT place_id FROM public.places WHERE source_area_key = p_area_key
  );

  -- Deleta tipos
  DELETE FROM public.place_types
  WHERE place_id IN (
    SELECT place_id FROM public.places WHERE source_area_key = p_area_key
  );

  -- Deleta presenças de usuários nesses lugares
  DELETE FROM public.user_presence
  WHERE place_id IN (
    SELECT place_id FROM public.places WHERE source_area_key = p_area_key
  );

  -- Deleta lugares
  DELETE FROM public.places WHERE source_area_key = p_area_key;

  GET DIAGNOSTICS deleted_count = ROW_COUNT;

  -- Deleta o registro da área
  DELETE FROM public.area_cache WHERE area_key = p_area_key;

  RETURN deleted_count;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;
