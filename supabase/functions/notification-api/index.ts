import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const FIREBASE_WEB_API_KEY = "AIzaSyC2zq58NsiDheJzyM4fAUsMmGYemLBbysI";
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });

async function uid(req: Request) {
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) throw new Error("missing_token");
  const response = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${FIREBASE_WEB_API_KEY}`, {
    method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ idToken: token }),
  });
  if (!response.ok) throw new Error("invalid_token");
  const id = (await response.json()).users?.[0]?.localId;
  if (!id) throw new Error("invalid_user");
  return String(id);
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    const userId = await uid(req);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
    const now = new Date().toISOString();
    if (req.method === "GET") {
      const history = new URL(req.url).searchParams.get("history") === "1";
      let query = db.from("app_notifications").select("*").eq("recipient_id", userId)
        .gt("expires_at", now).is("archived_at", null);
      query = history
        ? query.order("created_at", { ascending: false }).limit(100)
        : query.is("delivered_at", null).order("created_at", { ascending: true }).limit(50);
      const { data, error } = await query;
      if (error) throw error;
      return json({ notifications: data || [] });
    }
    if (req.method === "POST") {
      const body = await req.json();
      if (body.event) {
        const type = String(body.event.type || "");
        if (!["presence", "movement"].includes(type)) return json({ error: "invalid_event_type" }, 400);
        const title = String(body.event.title || "").trim().slice(0, 120);
        const eventBody = String(body.event.body || "").trim().slice(0, 300);
        const dedupeKey = String(body.event.dedupe_key || "").slice(0, 200) || null;
        if (!title || !eventBody) return json({ error: "invalid_event" }, 400);
        const { error } = await db.from("app_notifications").insert({ recipient_id: userId, type, title, body: eventBody, data: body.event.data || {}, dedupe_key: dedupeKey });
        if (error && error.code !== "23505") throw error;
        return json({ ok: true }, 201);
      }
      const deliveredIds = Array.isArray(body.delivered_ids) ? body.delivered_ids.map(String).slice(0, 100) : [];
      const readIds = Array.isArray(body.read_ids) ? body.read_ids.map(String).slice(0, 100) : [];
      const archivedIds = Array.isArray(body.archived_ids) ? body.archived_ids.map(String).slice(0, 100) : [];
      if (deliveredIds.length) {
        const { error } = await db.from("app_notifications").update({ delivered_at: now }).in("id", deliveredIds).eq("recipient_id", userId);
        if (error) throw error;
      }
      if (readIds.length) {
        const { error } = await db.from("app_notifications").update({ read_at: now, delivered_at: now }).in("id", readIds).eq("recipient_id", userId);
        if (error) throw error;
      }
      if (archivedIds.length) {
        const { error } = await db.from("app_notifications").update({ archived_at: now, read_at: now, delivered_at: now }).in("id", archivedIds).eq("recipient_id", userId);
        if (error) throw error;
      }
      return json({ ok: true });
    }
    return json({ error: "method_not_allowed" }, 405);
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    return json({ error: message }, message.includes("token") || message === "invalid_user" ? 401 : 500);
  }
});
