-- Restringe RPCs internas ao backend Gremlin.

alter function public.gremlin_mark_verified_content() security invoker;
revoke all on function public.gremlin_mark_verified_content() from public, anon, authenticated;
grant execute on function public.gremlin_mark_verified_content() to service_role;

revoke all on function public.gremlin_pulse_snapshot(text) from public, anon, authenticated;
grant execute on function public.gremlin_pulse_snapshot(text) to service_role;
