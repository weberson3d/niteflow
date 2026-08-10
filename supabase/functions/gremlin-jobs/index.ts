import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status,
  headers: { "Content-Type": "application/json" },
});

type JobResult = {
  key: string;
  status: number;
  outcome: string;
};

async function invokeInternal(
  baseUrl: string,
  serviceRole: string,
  functionName: string,
  body: Record<string, unknown>,
): Promise<{ status: number; body: Record<string, unknown> }> {
  const response = await fetch(`${baseUrl}/functions/v1/${functionName}`, {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${serviceRole}`,
      "apikey": serviceRole,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(25_000),
  });
  const payload = await response.json().catch(() => ({}));
  return { status: response.status, body: payload };
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
  const baseUrl = Deno.env.get("SUPABASE_URL") || "";
  const serviceRole = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") || "";
  const suppliedSecret = req.headers.get("x-gremlin-job-secret")?.trim() || "";
  if (!baseUrl || !serviceRole) return json({ error: "backend_not_configured" }, 500);
  const db = createClient(baseUrl, serviceRole, { auth: { persistSession: false } });
  const { data: expectedSecret, error: secretError } = await db.rpc("get_edge_secret", {
    p_name: "GREMLIN_JOB_SECRET",
  });
  if (secretError || !expectedSecret || !suppliedSecret || suppliedSecret !== String(expectedSecret)) {
    return json({ error: "job_secret_required" }, 401);
  }

  const input = await req.json().catch(() => ({}));
  const action = String(input.action || "").trim();
  const results: JobResult[] = [];
  if (action === "hourly_movement") {
    const { data: due, error } = await db.rpc("gremlin_places_due_for_live", { p_limit: 25 });
    if (error) return json({ error: error.message }, 500);
    for (const row of due || []) {
      const placeId = String(row.place_id || "");
      if (!placeId) continue;
      const result = await invokeInternal(baseUrl, serviceRole, "live-movement-api", {
        place_id: placeId,
        reason: "hourly_live_refresh",
      });
      results.push({
        key: placeId,
        status: result.status,
        outcome: String(
          result.body.status === "skipped"
            ? result.body.reason || "skipped"
            : result.body.status || result.body.reason || result.body.error || "unknown",
        ).slice(0, 100),
      });
      if (result.status === 402 || result.status === 429 || result.body.error === "provider_payment_required") break;
    }
  } else if (action === "catalog_demand") {
    const { data: due, error } = await db.rpc("gremlin_areas_due_for_discovery", { p_limit: 4 });
    if (error) return json({ error: error.message }, 500);
    for (const row of due || []) {
      const areaKey = String(row.area_key || "");
      if (!areaKey) continue;
      const result = await invokeInternal(baseUrl, serviceRole, "catalog-api", {
        latitude: Number(row.center_lat),
        longitude: Number(row.center_lng),
        reason: "city_demand_discovery",
      });
      const completed = result.status >= 200 && result.status < 300 && result.body.status === "mapped";
      const deferred = !completed && (result.status === 202 || result.status === 429);
      await db.from("gremlin_city_demands").update({
        status: completed ? "mapped" : deferred ? "deferred" : "pending",
        last_discovery_at: completed ? new Date().toISOString() : undefined,
        next_discovery_at: new Date(Date.now() + (completed ? 30 * 86400000 : deferred ? 86400000 : 3600000)).toISOString(),
        last_error: completed ? null : String(result.body.reason || result.body.error || `http_${result.status}`).slice(0, 500),
        updated_at: new Date().toISOString(),
      }).eq("area_key", areaKey);
      results.push({
        key: areaKey,
        status: result.status,
        outcome: String(result.body.status || result.body.reason || result.body.error || "unknown").slice(0, 100),
      });
    }
  } else if (action === "catalog_retry") {
    const areaKey = String(input.area_key || "").trim();
    if (!/^g2_-?\d+_-?\d+$/.test(areaKey)) return json({ error: "invalid_area_key" }, 400);
    const { data: demand, error } = await db.from("gremlin_city_demands")
      .select("area_key,center_lat,center_lng").eq("area_key", areaKey).maybeSingle();
    if (error) return json({ error: error.message }, 500);
    if (!demand) return json({ error: "area_demand_not_found" }, 404);
    const result = await invokeInternal(baseUrl, serviceRole, "catalog-api", {
      latitude: Number(demand.center_lat),
      longitude: Number(demand.center_lng),
      reason: "manual_admin_retry",
    });
    const completed = result.status >= 200 && result.status < 300 && result.body.status === "mapped";
    await db.from("gremlin_city_demands").update({
      status: completed ? "mapped" : "pending",
      last_discovery_at: completed ? new Date().toISOString() : undefined,
      next_discovery_at: new Date(Date.now() + (completed ? 30 * 86400000 : 86400000)).toISOString(),
      last_error: completed ? null : String(result.body.reason || result.body.error || `http_${result.status}`).slice(0, 500),
      updated_at: new Date().toISOString(),
    }).eq("area_key", areaKey);
    results.push({
      key: areaKey,
      status: result.status,
      outcome: String(result.body.status || result.body.reason || result.body.error || "unknown").slice(0, 100),
    });
  } else {
    return json({ error: "invalid_job_action" }, 400);
  }

  return json({ action, processed: results.length, results });
});
