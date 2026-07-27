import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const FIREBASE_WEB_API_KEY = "AIzaSyC2zq58NsiDheJzyM4fAUsMmGYemLBbysI";
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
async function authorized(req: Request) {
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) throw new Error("missing_token");
  const response = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${FIREBASE_WEB_API_KEY}`, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ idToken: token }) });
  if (!response.ok) throw new Error("invalid_token");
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
  for (const key of ["percentage", "percent", "occupancy", "current_percentage", "occupancy_percent", "current_popular_times_percentage"]) {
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

async function logProviderCall(
  db: any,
  values: {
    status: "success" | "empty" | "error";
    httpStatus: number | null;
    durationMs: number;
    placeId: string;
    errorMessage?: string | null;
  },
) {
  const { error } = await db.from("api_call_logs").insert({
    provider: "outscraper",
    operation: "live_place",
    status: values.status,
    http_status: values.httpStatus,
    duration_ms: values.durationMs,
    place_id: values.placeId,
    error_message: values.errorMessage?.slice(0, 500) || null,
  });
  if (error) console.error("api_call_log_failed", error.message);
}

function startOfNextFortalezaDay(now = new Date()): Date {
  // America/Fortaleza usa UTC-03:00 e não observa horário de verão.
  const local = new Date(now.getTime() - 3 * 60 * 60 * 1000);
  return new Date(Date.UTC(
    local.getUTCFullYear(),
    local.getUTCMonth(),
    local.getUTCDate() + 1,
    3,
  ));
}

async function emptyProbeGate(db: any, placeId: string): Promise<{
  blocked: boolean;
  status: number;
  error: string;
  retryAt?: string;
}> {
  const { data: movement, error: movementError } = await db.from("place_live_movement")
    .select("has_live_data,ever_had_live,outscraper_disabled")
    .eq("place_id", placeId)
    .maybeSingle();
  if (movementError) throw movementError;
  if (movement?.outscraper_disabled === true) {
    // 423 é reservado ao bloqueio global; o APK o usa para interromper toda
    // a rodada. Um bloqueio de apenas um lugar retorna 410.
    return { blocked: true, status: 410, error: "place_dead_zone" };
  }

  const { count: successfulCount, error: successfulError } = await db.from("api_call_logs")
    .select("id", { count: "exact", head: true })
    .eq("provider", "outscraper")
    .eq("place_id", placeId)
    .eq("status", "success");
  if (successfulError) throw successfulError;
  const everHadLive = movement?.ever_had_live === true ||
    movement?.has_live_data === true ||
    Number(successfulCount || 0) > 0;
  if (everHadLive) return { blocked: false, status: 200, error: "" };

  const todayStart = new Date(startOfNextFortalezaDay().getTime() - 24 * 60 * 60 * 1000);
  const [totalResult, todayResult] = await Promise.all([
    db.from("api_call_logs")
      .select("id", { count: "exact", head: true })
      .eq("provider", "outscraper")
      .eq("place_id", placeId)
      .eq("status", "empty")
      .eq("http_status", 200),
    db.from("api_call_logs")
      .select("id", { count: "exact", head: true })
      .eq("provider", "outscraper")
      .eq("place_id", placeId)
      .eq("status", "empty")
      .eq("http_status", 200)
      .gte("created_at", todayStart.toISOString()),
  ]);
  if (totalResult.error) throw totalResult.error;
  if (todayResult.error) throw todayResult.error;

  const emptyTotal = Number(totalResult.count || 0);
  if (emptyTotal >= 10) {
    const { error } = await db.from("place_live_movement").update({
      outscraper_disabled: true,
      outscraper_disabled_at: new Date().toISOString(),
      outscraper_disabled_reason: "auto_10_http_200_empty",
      next_attempt_at: null,
      no_live_attempts: emptyTotal,
      updated_at: new Date().toISOString(),
    }).eq("place_id", placeId);
    if (error) throw error;
    return { blocked: true, status: 410, error: "place_dead_zone" };
  }

  if (Number(todayResult.count || 0) >= 2) {
    const retryAt = startOfNextFortalezaDay().toISOString();
    const { error } = await db.from("place_live_movement").update({
      next_attempt_at: retryAt,
      no_live_attempts: emptyTotal,
      updated_at: new Date().toISOString(),
    }).eq("place_id", placeId);
    if (error) throw error;
    return { blocked: true, status: 429, error: "daily_empty_limit", retryAt };
  }
  return { blocked: false, status: 200, error: "" };
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    await authorized(req);
    if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
    const input = await req.json();
    const action = String(input.action || "").trim();
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
    const { data: runtimeSetting, error: settingError } = await db.from("app_runtime_settings")
      .select("bool_value").eq("key", "outscraper_calls_enabled").maybeSingle();
    if (settingError) throw settingError;
    const callsEnabled = runtimeSetting?.bool_value !== false;
    if (action === "status") return json({ outscraper_enabled: callsEnabled });

    const placeId = String(input.place_id || "").trim().slice(0, 240);
    const name = String(input.name || "").trim().slice(0, 160), address = String(input.address || "").trim().slice(0, 240);
    const latitude = Number(input.latitude), longitude = Number(input.longitude);
    if (!placeId || !name || !Number.isFinite(latitude) || !Number.isFinite(longitude)) return json({ error: "invalid_place" }, 400);
    if (!callsEnabled) return json({ error: "outscraper_disabled" }, 423);
    const probeGate = await emptyProbeGate(db, placeId);
    if (probeGate.blocked) {
      return json({
        error: probeGate.error,
        retry_at: probeGate.retryAt || null,
      }, probeGate.status);
    }
    const { data: key, error } = await db.rpc("get_edge_secret", { p_name: "OUTSCRAPER_API_KEY" });
    if (error || !key) throw new Error("provider_not_configured");
    const query = [name, address, `${latitude},${longitude}`].filter(Boolean).join(", ");
    const url = new URL("https://api.outscraper.com/google-maps-search");
    url.searchParams.set("query", query); url.searchParams.set("limit", "1"); url.searchParams.set("async", "false"); url.searchParams.set("language", "pt-BR"); url.searchParams.set("region", "BR"); url.searchParams.set("coordinates", `${latitude},${longitude}`);
    const providerStartedAt = Date.now();
    let response: Response;
    try {
      response = await fetch(url, { headers: { "X-API-KEY": String(key) } });
    } catch (providerError) {
      const message = providerError instanceof Error ? providerError.message : "provider_network_error";
      await logProviderCall(db, {
        status: "error",
        httpStatus: null,
        durationMs: Date.now() - providerStartedAt,
        placeId,
        errorMessage: message,
      });
      throw providerError;
    }

    const body = await response.text();
    let callStatus: "success" | "empty" | "error" = response.ok ? "empty" : "error";
    let callError: string | null = response.ok ? null : `provider_http_${response.status}`;
    try {
      if (response.ok) {
        const payload = JSON.parse(body);
        const place = firstPlace(payload);
        if (place && String(place.place_id || "") === placeId) {
          const now = new Date();
          const live = liveSnapshot(place, now);
          const validUntil = new Date(now.getTime() + 60 * 60 * 1000);
          callStatus = live.hasLive ? "success" : "empty";
          const percent = live.hasLive ? live.percent : null;
          const { error: persistError } = await db.from("place_live_movement").upsert({
            place_id: placeId,
            live_percent: percent,
            live_payload: place,
            has_live_data: live.hasLive,
            is_live_open: live.hasLive ? true : null,
            fetched_at: now.toISOString(),
            valid_until: validUntil.toISOString(),
            next_attempt_at: validUntil.toISOString(),
            last_error: null,
            updated_at: now.toISOString(),
            ...(live.hasLive ? {
              last_live_at: now.toISOString(),
              ever_had_live: true,
              probe_stage: "trusted",
              stage_misses: 0,
            } : {}),
          }, { onConflict: "place_id" });
          if (persistError) throw persistError;
        } else {
          callStatus = "error";
          callError = place ? "place_id_mismatch" : "empty_provider_payload";
        }
      }
    } catch (processingError) {
      callStatus = "error";
      callError = processingError instanceof Error ? processingError.message : "response_processing_error";
      await logProviderCall(db, {
        status: callStatus,
        httpStatus: response.status,
        durationMs: Date.now() - providerStartedAt,
        placeId,
        errorMessage: callError,
      });
      throw processingError;
    }
    await logProviderCall(db, {
      status: callStatus,
      httpStatus: response.status,
      durationMs: Date.now() - providerStartedAt,
      placeId,
      errorMessage: callError,
    });
    return new Response(body, { status: response.status, headers: { ...cors, "Content-Type": "application/json" } });
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    return json({ error: message }, message.includes("token") ? 401 : 500);
  }
});
