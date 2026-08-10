import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { firebaseIdentity } from "../_shared/firebase.ts";

const DEVELOPER_EMAIL = "weberson.v10@gmail.com";
const CATALOG_STATES = [
  "candidate", "pending_review", "approved", "rejected", "hidden_no_media",
  "suspended", "awaiting_refresh", "permanently_closed",
];
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
const cleanText = (value: unknown, max = 160) => String(value || "").trim().slice(0, max);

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
    const action = cleanText(input.action || "dashboard", 80);
    if (action === "access") return json({ developer: true });
    if (action === "probe_movement") {
      const placeId = cleanText(input.place_id, 200);
      if (!placeId) return json({ error: "invalid_place" }, 400);
      const serviceRole = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
      const response = await fetch(`${Deno.env.get("SUPABASE_URL")!}/functions/v1/live-movement-api`, {
        method: "POST",
        headers: { "Authorization": `Bearer ${serviceRole}`, "apikey": serviceRole, "Content-Type": "application/json" },
        body: JSON.stringify({ place_id: placeId, reason: "manual_admin_retry" }),
        signal: AbortSignal.timeout(25_000),
      });
      const result = await response.json().catch(() => ({ error: "invalid_movement_response" }));
      return json(result, response.status);
    }
    if (action === "set_outscraper_enabled") {
      if (typeof input.enabled !== "boolean") return json({ error: "invalid_enabled_value" }, 400);
      const enabled = input.enabled === true;
      const { error } = await db.from("app_runtime_settings").upsert({ key: "outscraper_calls_enabled", bool_value: enabled, updated_by: identity.uid, updated_at: new Date().toISOString() });
      if (error) throw new Error("outscraper_setting_failed");
      return json({ outscraper_enabled: enabled });
    }
    if (action === "delete_area") {
      const areaKey = cleanText(input.area_key, 120);
      if (!areaKey) return json({ error: "invalid_area" }, 400);
      const { data, error } = await db.rpc("delete_area_cascade", { p_area_key: areaKey });
      if (error) throw error;
      return json({ deleted_places: Number(data || 0) });
    }
    if (action === "retry_area") {
      const areaKey = cleanText(input.area_key, 120);
      if (!areaKey) return json({ error: "invalid_area" }, 400);
      const { data, error } = await db.rpc("retry_area_mapping", { p_area_key: areaKey });
      if (error) throw error;
      return json({ released: data === true });
    }
    if (action === "suspend_place" || action === "restore_place") {
      const placeId = cleanText(input.place_id, 200);
      if (!placeId) return json({ error: "invalid_place" }, 400);
      const restoring = action === "restore_place";
      const update = restoring
        ? { state: "awaiting_refresh", state_reason: "developer_restore_requested", manual_override: false, hidden_at: null, next_evaluation_at: new Date().toISOString(), updated_at: new Date().toISOString() }
        : { state: "suspended", state_reason: "developer_suspended", manual_override: true, hidden_at: new Date().toISOString(), updated_at: new Date().toISOString() };
      const { data, error } = await db.from("gremlin_place_catalog").update(update).eq("place_id", placeId).select("place_id,state").maybeSingle();
      if (error) throw error;
      if (!data) return json({ error: "place_not_found" }, 404);
      if (restoring) {
        const { error: refreshError } = await db.rpc("gremlin_refresh_catalog_approval");
        if (refreshError) throw refreshError;
      }
      const { data: refreshed, error: refreshedError } = await db.from("gremlin_place_catalog").select("place_id,state").eq("place_id", placeId).single();
      if (refreshedError) throw refreshedError;
      return json({ place_id: refreshed.place_id, state: refreshed.state });
    }
    if (action === "cleanup_self") {
      const target = cleanText(input.target, 60);
      if (target === "recommendation_history") {
        const { data, error } = await db.from("gremlin_recommendation_signals").delete().eq("user_id", identity.uid).select("id");
        if (error) throw error;
        return json({ target, removed: data?.length || 0 });
      }
      if (target === "favorites") {
        const { data, error } = await db.from("gremlin_favorites").delete().eq("user_id", identity.uid).select("place_id");
        if (error) throw error;
        return json({ target, removed: data?.length || 0 });
      }
      if (target === "notifications") {
        const { data, error } = await db.from("app_notifications").update({ archived_at: new Date().toISOString() }).eq("recipient_id", identity.uid).is("archived_at", null).select("id");
        if (error) throw error;
        return json({ target, removed: data?.length || 0 });
      }
      if (target === "pending_uploads") {
        const { data: reservations, error: reservationError } = await db.from("gremlin_upload_reservations")
          .update({ state: "cancelled" }).eq("user_id", identity.uid).in("state", ["reserved", "uploaded"])
          .select("id,storage_bucket,storage_path");
        if (reservationError) throw reservationError;
        const rows = reservations || [];
        const pathsByBucket = new Map<string, string[]>();
        for (const row of rows) pathsByBucket.set(row.storage_bucket, [...(pathsByBucket.get(row.storage_bucket) || []), row.storage_path]);
        for (const [bucket, paths] of pathsByBucket) {
          const { error } = await db.storage.from(bucket).remove(paths);
          if (error) throw error;
        }
        return json({ target, removed: rows.length });
      }
      return json({ error: "invalid_cleanup_target" }, 400);
    }
    if (action !== "dashboard") return json({ error: "invalid_action" }, 400);

    const today = new Date().toLocaleDateString("en-CA", { timeZone: "America/Fortaleza" });
    const appCountQueries = [
      db.from("social_profiles").select("user_id", { count: "exact", head: true }),
      db.from("gremlin_visits").select("id", { count: "exact", head: true }),
      db.from("gremlin_favorites").select("place_id", { count: "exact", head: true }),
      db.from("gremlin_reviews").select("id", { count: "exact", head: true }),
      db.from("gremlin_posts").select("id", { count: "exact", head: true }),
    ];
    const myCountQueries = [
      db.from("gremlin_favorites").select("place_id", { count: "exact", head: true }).eq("user_id", identity.uid),
      db.from("gremlin_visits").select("id", { count: "exact", head: true }).eq("user_id", identity.uid),
      db.from("gremlin_reviews").select("id", { count: "exact", head: true }).eq("user_id", identity.uid),
      db.from("gremlin_posts").select("id", { count: "exact", head: true }).eq("user_id", identity.uid),
      db.from("gremlin_recommendation_signals").select("id", { count: "exact", head: true }).eq("user_id", identity.uid),
      db.from("app_notifications").select("id", { count: "exact", head: true }).eq("recipient_id", identity.uid).is("archived_at", null),
      db.from("gremlin_upload_reservations").select("id", { count: "exact", head: true }).eq("user_id", identity.uid).in("state", ["reserved", "uploaded"]),
    ];
    const catalogCountQueries = CATALOG_STATES.map((state) =>
      db.from("gremlin_place_catalog").select("place_id", { count: "exact", head: true }).eq("state", state)
    );
    const [areasResult, liveResult, logsResult, settingResult, placeHistoryResult, usageResult, policiesResult, recentCatalogResult, mediaResult, appCounts, myCounts, catalogCounts] = await Promise.all([
      db.from("area_cache").select("area_key,center_lat,center_lng,radius_m,status,places_count,mapped_at").order("mapped_at", { ascending: false, nullsFirst: false }).limit(100),
      db.from("place_live_movement").select("has_live_data,no_live_until,no_live_attempts,last_error,updated_at").limit(1000),
      db.from("api_call_logs").select("provider,status,created_at").order("created_at", { ascending: false }).limit(500),
      db.from("app_runtime_settings").select("bool_value").eq("key", "outscraper_calls_enabled").maybeSingle(),
      db.rpc("get_outscraper_place_history", { p_limit: 25 }),
      db.from("gremlin_provider_daily_usage").select("provider,operation,calls,successes,empty_results,errors,skipped,updated_at").eq("usage_date", today),
      db.from("gremlin_provider_policies").select("provider,operation,enabled,daily_call_limit,window_minutes,updated_at").order("provider"),
      db.from("gremlin_place_catalog").select("place_id,city_name,category_name,state,quality_score,state_reason,created_at,updated_at").order("created_at", { ascending: false }).limit(40),
      db.from("gremlin_place_media_assets").select("validation_state").limit(1000),
      Promise.all(appCountQueries), Promise.all(myCountQueries), Promise.all(catalogCountQueries),
    ]);
    const directResults = [areasResult, liveResult, logsResult, settingResult, placeHistoryResult, usageResult, policiesResult, recentCatalogResult, mediaResult];
    for (const result of directResults) if (result.error) throw result.error;
    for (const result of [...appCounts, ...myCounts, ...catalogCounts]) if (result.error) throw result.error;

    const recentCatalog = recentCatalogResult.data || [];
    const placeIds = recentCatalog.map((row: any) => row.place_id);
    const placesResult = placeIds.length
      ? await db.from("places").select("place_id,name").in("place_id", placeIds)
      : { data: [], error: null };
    if (placesResult.error) throw placesResult.error;
    const names = new Map((placesResult.data || []).map((row: any) => [row.place_id, row.name]));
    const live = liveResult.data || [], logs = logsResult.data || [], media = mediaResult.data || [];
    const google = logs.filter((row: any) => row.provider === "google_places");
    const outscraper = logs.filter((row: any) => row.provider === "outscraper");
    const recentErrors = live.filter((row: any) => row.last_error).sort((a: any, b: any) => String(b.updated_at).localeCompare(String(a.updated_at))).slice(0, 3).map(() => "Falha recente de movimento");
    const usages = usageResult.data || [];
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
        sample_size: logs.length,
        google_total: google.length, google_errors: google.filter((row: any) => row.status === "error").length,
        outscraper_total: outscraper.length, outscraper_errors: outscraper.filter((row: any) => row.status === "error").length,
        last_provider: logs[0]?.provider || null, last_at: logs[0]?.created_at || null,
      },
      provider_usage: (policiesResult.data || []).map((policy: any) => {
        const usage = usages.find((row: any) => row.provider === policy.provider && row.operation === policy.operation);
        return { ...policy, calls: usage?.calls || 0, successes: usage?.successes || 0, empty_results: usage?.empty_results || 0, errors: usage?.errors || 0, skipped: usage?.skipped || 0, usage_updated_at: usage?.updated_at || null };
      }),
      app_stats: {
        users: appCounts[0].count || 0, visits: appCounts[1].count || 0, favorites: appCounts[2].count || 0,
        reviews: appCounts[3].count || 0, posts: appCounts[4].count || 0,
        media_valid: media.filter((row: any) => row.validation_state === "valid").length,
        media_attention: media.filter((row: any) => ["broken", "invalid", "needs_moderation"].includes(row.validation_state)).length,
      },
      my_data: {
        favorites: myCounts[0].count || 0, visits: myCounts[1].count || 0, reviews: myCounts[2].count || 0,
        posts: myCounts[3].count || 0, recommendation_signals: myCounts[4].count || 0,
        notifications: myCounts[5].count || 0, pending_uploads: myCounts[6].count || 0,
      },
      catalog_states: CATALOG_STATES.map((state, index) => ({ state, count: catalogCounts[index].count || 0 })),
      recent_catalog_places: recentCatalog.map((row: any) => ({ ...row, name: names.get(row.place_id) || row.place_id })),
      recent_outscraper_places: placeHistoryResult.data || [],
    });
  } catch (error) {
    console.error("developer-api", error);
    const message = error instanceof Error ? error.message : "internal_error";
    const authError = message.includes("token") || message.includes("authorization");
    return json({ error: authError ? "invalid_token" : message === "outscraper_setting_failed" ? message : "internal_error" }, authError ? 401 : 500);
  }
});
