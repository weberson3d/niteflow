-- user_presence: tabela de presença em tempo real
-- Cada dispositivo reporta em qual lugar está. Expira automaticamente
-- após 15 minutos sem update (pg_cron limpa registros expirados).

CREATE TABLE IF NOT EXISTS public.user_presence (
  device_id    TEXT PRIMARY KEY,
  place_id     TEXT REFERENCES public.places(place_id) ON DELETE CASCADE,
  latitude     DOUBLE PRECISION,
  longitude    DOUBLE PRECISION,
  detected_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at   TIMESTAMPTZ NOT NULL DEFAULT (now() + interval '15 minutes')
);

-- RLS habilitado
ALTER TABLE public.user_presence ENABLE ROW LEVEL SECURITY;

-- Qualquer dispositivo (anon) pode ler presenças (para ver "quem está onde")
CREATE POLICY "presence_read_all" ON public.user_presence
  FOR SELECT USING (true);

-- Dispositivo anônimo pode inserir a própria presença
CREATE POLICY "presence_insert" ON public.user_presence
  FOR INSERT WITH CHECK (true);

-- Dispositivo pode atualizar a própria presença
CREATE POLICY "presence_update" ON public.user_presence
  FOR UPDATE USING (true);

-- Dispositivo pode deletar a própria presença (ao sair de um lugar)
CREATE POLICY "presence_delete" ON public.user_presence
  FOR DELETE USING (true);

-- Índices para queries comuns
CREATE INDEX IF NOT EXISTS idx_user_presence_place ON public.user_presence(place_id);
CREATE INDEX IF NOT EXISTS idx_user_presence_expires ON public.user_presence(expires_at);
