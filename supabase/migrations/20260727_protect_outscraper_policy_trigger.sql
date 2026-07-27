-- A função é exclusiva do gatilho de api_call_logs e não deve ser invocada
-- como RPC por clientes REST.
revoke all on function public.apply_outscraper_empty_policy()
  from public, anon, authenticated;
