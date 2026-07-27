import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const FIREBASE_WEB_API_KEY = "AIzaSyC2zq58NsiDheJzyM4fAUsMmGYemLBbysI";
const DEVELOPER_EMAIL = "weberson.v10@gmail.com";
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });

async function firebaseIdentity(req: Request) {
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) throw new Error("missing_token");
  const response = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${FIREBASE_WEB_API_KEY}`, {
    method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ idToken: token }),
  });
  const account = (await response.json()).users?.[0];
  if (!response.ok || !account?.localId) throw new Error("invalid_token");
  return { uid: String(account.localId), email: String(account.email || "").trim().toLowerCase() };
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    const identity = await firebaseIdentity(req);
    if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, { auth: { persistSession: false } });
    const { data: registered, error: developerError } = await db.from("app_developers").select("user_id").eq("user_id", identity.uid).maybeSingle();
    if (developerError) throw developerError;
    if (identity.email !== DEVELOPER_EMAIL && !registered) return json({ error: "developer_required" }, 403);

    const input = await req.json();
    const action = String(input.action || "dashboard");
    if (action === "set_outscraper_enabled") {
      const enabled = input.enabled === true;
      const { error } = await db.from("app_runtime_settings").upsert({ key: "outscraper_calls_enabled", bool_value: enabled, updated_by: identity.uid, updated_at: new Date().toISOString() });
      if (error) throw new Error("outscraper_setting_failed");
      return json({ outscraper_enabled: enabled });
    }
    if (action === "delete_area") {
      const areaKey = String(input.area_key || "").trim().slice(0, 120);
      if (!areaKey) return json({ error: "invalid_area" }, 400);
      const { data, error } = await db.rpc("delete_area_cascade", { p_area_key: areaKey });
      if (error) throw error;
      return json({ deleted_places: Number(data || 0) });
    }
    if (action === "retry_area") {
      const areaKey = String(input.area_key || "").trim().slice(0, 120);
      if (!areaKey) return json({ error: "invalid_area" }, 400);
      const { data, error } = await db.rpc("retry_area_mapping", { p_area_key: areaKey });
      if (error) throw error;
      return json({ released: data === true });
    }
    if (action !== "dashboard") return json({ error: "invalid_action" }, 400);

    const [areasResult, liveResult, logsResult, settingResult, placeHistoryResult] = await Promise.all([
      db.from("area_cache").select("area_key,center_lat,center_lng,radius_m,status,places_count,mapped_at").order("mapped_at", { ascending: false, nullsFirst: false }),
      db.from("place_live_movement").select("has_live_data,no_live_until,no_live_attempts,last_error,updated_at"),
      db.from("api_call_logs").select("provider,status,created_at").order("created_at", { ascending: false }).limit(500),
      db.from("app_runtime_settings").select("bool_value").eq("key", "outscraper_calls_enabled").maybeSingle(),
      db.rpc("get_outscraper_place_history", { p_limit: 25 }),
    ]);
    for (const result of [areasResult, liveResult, logsResult, settingResult, placeHistoryResult]) if (result.error) throw result.error;
    const live = liveResult.data || [], logs = logsResult.data || [];
    const google = logs.filter((row: any) => row.provider === "google_places");
    const outscraper = logs.filter((row: any) => row.provider === "outscraper");
    const recentErrors = live.filter((row: any) => row.last_error).sort((a: any, b: any) => String(b.updated_at).localeCompare(String(a.updated_at))).slice(0, 3).map((row: any) => String(row.last_error));
    return json({
      areas: areasResult.data || [],
      outscraper_enabled: settingResult.data?.bool_value !== false,
      live_movement: {
        total_places: live.length,
        with_live_data: live.filter((row: any) => row.has_live_data === true).length,
        without_live_data: live.filter((row: any) => row.has_live_data !== true).length,
        in_cooldown: live.filter((row: any) => row.no_live_until).length,
        failed_attempts: live.reduce((sum: number, row: any) => sum + Number(row.no_live_attempts || 0), 0),
        recent_errors: recentErrors,
      },
      api_calls: {
        google_total: google.length, google_errors: google.filter((row: any) => row.status === "error").length,
        outscraper_total: outscraper.length, outscraper_errors: outscraper.filter((row: any) => row.status === "error").length,
        last_provider: logs[0]?.provider || null, last_at: logs[0]?.created_at || null,
      },
      recent_outscraper_places: placeHistoryResult.data || [],
    });
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    return json({ error: message }, message.includes("token") ? 401 : 500);
  }
});
