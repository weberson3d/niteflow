import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status,
  headers: { ...cors, "Content-Type": "application/json" },
});
const requestedFields = [
  "place_id",
  "time_zone",
  "popular_times",
  "current_popular_times",
  "current_popular_times_percentage",
  "business_status",
  "working_hours",
];
const allowedReasons = new Set(["hourly_live_refresh", "weekly_retry", "manual_admin_retry"]);

function requireServiceRole(req: Request): void {
  const supplied = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "").trim();
  const expected = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();
  if (!expected || !supplied || supplied !== expected) throw new Error("service_role_required");
}

function firstPlace(payload: any): any | null {
  const data = payload?.data;
  if (!Array.isArray(data) || !data.length) return null;
  const first = data[0];
  return Array.isArray(first) ? first[0] ?? null : first;
}

function numberInRange(value: unknown): number | null {
  const number = Number(value);
  return Number.isFinite(number) && number >= 0 && number <= 100 ? Math.round(number) : null;
}

function readPercent(value: any): number | null {
  if (!value || typeof value !== "object") return null;
  for (const key of [
    "percentage",
    "percent",
    "occupancy",
    "current_percentage",
    "occupancy_percent",
    "current_popular_times_percentage",
  ]) {
    const percent = numberInRange(value[key]);
    if (percent !== null) return percent;
  }
  return null;
}

function readHour(value: any): number | null {
  const raw = value?.time ?? value?.hour;
  if (typeof raw === "number") return raw >= 0 && raw <= 23 ? Math.trunc(raw) : null;
  if (typeof raw !== "string") return null;
  const match = raw.match(/\d{1,2}/);
  const hour = match ? Number(match[0]) : NaN;
  return Number.isInteger(hour) && hour >= 0 && hour <= 23 ? hour : null;
}

function localHour(now: Date, timeZone: unknown): number {
  const zone = typeof timeZone === "string" && timeZone.trim() ? timeZone : "America/Fortaleza";
  try {
    const part = new Intl.DateTimeFormat("en-US", {
      timeZone: zone,
      hour: "2-digit",
      hour12: false,
    }).formatToParts(now).find((item) => item.type === "hour")?.value;
    const hour = Number(part);
    if (Number.isInteger(hour)) return hour % 24;
  } catch {
    // Fuso inválido do provedor: usa o fuso padrão do produto.
  }
  return Number(new Intl.DateTimeFormat("en-US", {
    timeZone: "America/Fortaleza",
    hour: "2-digit",
    hour12: false,
  }).format(now)) % 24;
}

function liveSnapshot(place: any, now: Date): { percent: number | null; hasLive: boolean } {
  const direct = place?.current_popular_times || place?.live_popular_times;
  const fromPopular = Array.isArray(place?.popular_times)
    ? place.popular_times.find((item: any) => String(item?.day || "").toLowerCase() === "live")
    : null;
  const candidate = direct && typeof direct === "object" ? direct : fromPopular;
  if (!candidate) return { percent: null, hasLive: false };
  const reportedHour = readHour(candidate);
  if (reportedHour !== null) {
    const ageHours = (localHour(now, place?.time_zone) - reportedHour + 24) % 24;
    if (ageHours > 1) return { percent: null, hasLive: false };
  }
  const percent = readPercent(candidate) ?? numberInRange(place?.current_popular_times_percentage);
  return { percent, hasLive: percent !== null };
}

function normalizePopularTimes(value: unknown): unknown[] {
  if (!Array.isArray(value)) return [];
  return value.slice(0, 8).map((day: any) => ({
    day: day?.day ?? null,
    popular_times: Array.isArray(day?.popular_times)
      ? day.popular_times.slice(0, 24).map((slot: any) => ({
        hour: readHour(slot),
        percentage: readPercent(slot),
      })).filter((slot: any) => slot.hour !== null && slot.percentage !== null)
      : [],
  })).filter((day: any) => day.day !== null);
}

function normalizedPayload(place: any) {
  const current = place?.current_popular_times && typeof place.current_popular_times === "object"
    ? {
      hour: readHour(place.current_popular_times),
      percentage: readPercent(place.current_popular_times),
      title: String(
        place.current_popular_times.title || place.current_popular_times.label || place.current_popular_times.status || "",
      ).trim().slice(0, 120) || null,
    }
    : null;
  return {
    place_id: String(place?.place_id || ""),
    time_zone: String(place?.time_zone || "").trim().slice(0, 80) || null,
    popular_times: normalizePopularTimes(place?.popular_times),
    current_popular_times: current,
    current_popular_times_percentage: numberInRange(place?.current_popular_times_percentage),
    business_status: String(place?.business_status || "").trim().slice(0, 80) || null,
  };
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  let callId: string | null = null;
  let db: any = null;
  const startedAt = Date.now();
  try {
    requireServiceRole(req);
    if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
    const input = await req.json();
    const placeId = String(input.place_id || "").trim().slice(0, 240);
    const reason = String(input.reason || "hourly_live_refresh").trim();
    if (!placeId) return json({ error: "invalid_place" }, 400);
    if (!allowedReasons.has(reason)) return json({ error: "invalid_reason" }, 400);
    const manualRetry = reason === "manual_admin_retry";

    db = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
      { auth: { persistSession: false } },
    );
    const [{ data: place, error: placeError }, { data: catalog, error: catalogError }, { data: movement, error: movementError }] = await Promise.all([
      db.from("places").select(
        "place_id,name,formatted_address,short_formatted_address,vicinity,latitude,longitude,business_status,open_now,current_opening_hours",
      ).eq("place_id", placeId).maybeSingle(),
      db.from("gremlin_place_catalog").select("state,valid_media_count").eq("place_id", placeId).maybeSingle(),
      db.from("place_live_movement").select(
        "outscraper_disabled,next_attempt_at,no_live_attempts,stage_misses,ever_had_live,total_probe_attempts,total_live_checks",
      ).eq("place_id", placeId).maybeSingle(),
    ]);
    if (placeError) throw placeError;
    if (catalogError) throw catalogError;
    if (movementError) throw movementError;
    if (!place || catalog?.state !== "approved" || Number(catalog?.valid_media_count || 0) < 1 || place.business_status !== "OPERATIONAL") {
      return json({ status: "skipped", reason: "place_not_eligible" }, 200);
    }
    if (movement?.outscraper_disabled === true) {
      return json({ status: "skipped", reason: "place_manually_disabled" }, 200);
    }
    const nextAttemptAt = movement?.next_attempt_at ? Date.parse(String(movement.next_attempt_at)) : NaN;
    if (!manualRetry && Number.isFinite(nextAttemptAt) && nextAttemptAt > Date.now()) {
      return json({ status: "skipped", reason: "not_due", retry_at: movement.next_attempt_at }, 200);
    }
    const providerOpenNow = typeof place.current_opening_hours?.openNow === "boolean"
      ? place.current_opening_hours.openNow
      : null;
    if (!manualRetry && !(providerOpenNow ?? (place.open_now === true))) {
      return json({ status: "skipped", reason: "closed_now" }, 200);
    }

    const { data: runtimeSetting, error: settingError } = await db.from("app_runtime_settings")
      .select("bool_value").eq("key", "outscraper_calls_enabled").maybeSingle();
    if (settingError) throw settingError;
    if (runtimeSetting?.bool_value === false) return json({ status: "skipped", reason: "provider_disabled" }, 200);

    const { data: providerClaim, error: providerClaimError } = await db.rpc("gremlin_claim_provider_call", {
      p_provider: "outscraper",
      p_operation: "live_place",
      p_reason: reason,
      p_place_id: placeId,
      p_area_key: null,
      p_window_start: new Date().toISOString(),
      p_requested_fields: requestedFields,
    });
    if (providerClaimError) throw providerClaimError;
    if (!providerClaim?.allowed) {
      return json({
        status: "skipped",
        reason: providerClaim?.reason || "provider_call_blocked",
        retry_at: providerClaim?.window_end || null,
      }, providerClaim?.reason === "daily_limit_reached" ? 429 : 200);
    }
    callId = String(providerClaim.call_id);

    const { data: key, error: keyError } = await db.rpc("get_edge_secret", { p_name: "OUTSCRAPER_API_KEY" });
    if (keyError || !key) throw new Error("provider_not_configured");
    const query = [
      String(place.name || "").trim(),
      String(place.formatted_address || place.short_formatted_address || place.vicinity || "").trim(),
      `${place.latitude},${place.longitude}`,
    ].filter(Boolean).join(", ");
    const url = new URL("https://api.outscraper.com/google-maps-search");
    url.searchParams.set("query", query);
    url.searchParams.set("limit", "1");
    url.searchParams.set("async", "false");
    url.searchParams.set("language", "pt-BR");
    url.searchParams.set("region", "BR");
    url.searchParams.set("coordinates", `${place.latitude},${place.longitude}`);
    url.searchParams.set("fields", requestedFields.join(","));

    const response = await fetch(url, {
      headers: { "X-API-KEY": String(key) },
      signal: AbortSignal.timeout(15_000),
    });
    const rawText = await response.text();
    if (!response.ok) {
      await db.rpc("gremlin_finish_provider_call", {
        p_call_id: callId,
        p_status: "error",
        p_http_status: response.status,
        p_duration_ms: Date.now() - startedAt,
        p_error_message: `provider_http_${response.status}`,
      });
      callId = null;
      if (response.status === 402) {
        await db.from("app_runtime_settings").update({
          bool_value: false,
          updated_at: new Date().toISOString(),
        }).eq("key", "outscraper_calls_enabled");
        return json({ error: "provider_payment_required" }, 402);
      }
      return json({ error: "provider_unavailable", provider_http_status: response.status }, 502);
    }

    const payload = JSON.parse(rawText || "{}");
    const providerPlace = firstPlace(payload);
    if (providerPlace && String(providerPlace.place_id || "") !== placeId) {
      throw new Error("place_id_mismatch");
    }
    const now = new Date();
    const live = providerPlace ? liveSnapshot(providerPlace, now) : { percent: null, hasLive: false };
    const normalized = providerPlace ? normalizedPayload(providerPlace) : { place_id: placeId, popular_times: [] };
    const { data: recordedRows, error: persistError } = await db.rpc("gremlin_record_movement_probe", {
      p_place_id: placeId,
      p_has_live: live.hasLive,
      p_live_percent: live.percent,
      p_payload: normalized,
      p_at: now.toISOString(),
    });
    if (persistError) throw persistError;
    const recorded = Array.isArray(recordedRows) ? recordedRows[0] : recordedRows;

    await db.rpc("gremlin_finish_provider_call", {
      p_call_id: callId,
      p_status: live.hasLive ? "success" : "empty",
      p_http_status: response.status,
      p_duration_ms: Date.now() - startedAt,
      p_error_message: null,
    });
    callId = null;
    return json({
      place_id: placeId,
      status: live.hasLive ? "live" : "no_live_data",
      live_percent: live.percent,
      fetched_at: now.toISOString(),
      valid_until: recorded?.valid_until || null,
      next_attempt_at: recorded?.next_attempt_at || null,
      consecutive_misses: Number(recorded?.consecutive_misses || 0),
      probe_stage: recorded?.probe_stage || null,
      confidence: live.hasLive ? "high" : "low",
    });
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    if (db && callId) {
      await db.rpc("gremlin_finish_provider_call", {
        p_call_id: callId,
        p_status: "error",
        p_http_status: null,
        p_duration_ms: Date.now() - startedAt,
        p_error_message: message,
      });
    }
    return json({ error: message }, message === "service_role_required" ? 401 : 500);
  }
});
