import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, content-type, x-event-id, x-latitude, x-longitude, x-file-type",
};
const FIREBASE_WEB_API_KEY = "AIzaSyC2zq58NsiDheJzyM4fAUsMmGYemLBbysI";

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status,
  headers: { ...cors, "Content-Type": "application/json" },
});

async function firebaseUser(req: Request) {
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) throw new Error("missing_token");
  const response = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${FIREBASE_WEB_API_KEY}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ idToken: token }),
  });
  if (!response.ok) throw new Error("invalid_token");
  const payload = await response.json();
  const account = payload.users?.[0];
  if (!account?.localId) throw new Error("invalid_user");
  return { uid: String(account.localId), name: String(account.displayName || account.email?.split("@")[0] || "Usuário") };
}

function meters(aLat: number, aLng: number, bLat: number, bLng: number) {
  const r = 6371000;
  const p1 = aLat * Math.PI / 180;
  const p2 = bLat * Math.PI / 180;
  const dp = (bLat - aLat) * Math.PI / 180;
  const dl = (bLng - aLng) * Math.PI / 180;
  const h = Math.sin(dp / 2) ** 2 + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) ** 2;
  return 2 * r * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    const user = await firebaseUser(req);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
    const url = new URL(req.url);

    if (req.method === "GET") {
      const lat = Number(url.searchParams.get("lat"));
      const lng = Number(url.searchParams.get("lng"));
      if (!Number.isFinite(lat) || !Number.isFinite(lng)) return json({ error: "location_required" }, 400);
      const { data: links, error: linkError } = await db.from("user_friendships").select("friend_id").eq("user_id", user.uid);
      if (linkError) throw linkError;
      const allowedPrivate = new Set([user.uid, ...(links || []).map((it) => it.friend_id)]);
      const { data, error } = await db.from("user_events")
        .select("*,event_stories(*)")
        .gt("expires_at", new Date().toISOString())
        .order("created_at", { ascending: false });
      if (error) throw error;
      const visible = (data || []).filter((event) => {
        if (event.visibility === "private") return allowedPrivate.has(event.creator_id);
        return meters(lat, lng, event.latitude, event.longitude) <= 20000;
      });
      const events = await Promise.all(visible.map(async (event) => ({
        ...event,
        event_stories: await Promise.all((event.event_stories || [])
          .filter((story: any) => new Date(story.expires_at) > new Date())
          .map(async (story: any) => {
            const signed = await db.storage.from("event-stories").createSignedUrl(story.image_path, 3600);
            return { ...story, image_url: signed.data?.signedUrl || "", owned_by_me: story.author_id === user.uid };
          })),
      })));
      return json({ events });
    }

    if (req.method === "POST" && url.pathname.endsWith("/event-api")) {
      const body = await req.json();
      const visibility = body.visibility === "private" ? "private" : "public";
      const hours = visibility === "public" ? 24 : Math.max(1, Math.min(24, Number(body.validity_hours) || 1));
      const lat = Number(body.latitude), lng = Number(body.longitude);
      if (!String(body.title || "").trim() || !Number.isFinite(lat) || !Number.isFinite(lng)) return json({ error: "invalid_event" }, 400);
      const { data, error } = await db.from("user_events").insert({
        creator_id: user.uid,
        creator_name: user.name,
        title: String(body.title).trim().slice(0, 80),
        note: String(body.note || "").trim().slice(0, 500),
        visibility,
        latitude: lat,
        longitude: lng,
        expires_at: new Date(Date.now() + hours * 3600000).toISOString(),
      }).select().single();
      if (error) throw error;
      return json({ event: data }, 201);
    }

    if (req.method === "POST" && url.pathname.endsWith("/story")) {
      const eventId = req.headers.get("x-event-id") || "";
      const lat = Number(req.headers.get("x-latitude")), lng = Number(req.headers.get("x-longitude"));
      const fileType = req.headers.get("x-file-type") || "image/jpeg";
      const { data: event, error: eventError } = await db.from("user_events").select("*").eq("id", eventId).gt("expires_at", new Date().toISOString()).single();
      if (eventError || !event) return json({ error: "event_not_found" }, 404);
      if (!Number.isFinite(lat) || !Number.isFinite(lng) || meters(lat, lng, event.latitude, event.longitude) > 80) return json({ error: "too_far" }, 403);
      const bytes = new Uint8Array(await req.arrayBuffer());
      if (!bytes.length || bytes.length > 8388608 || !["image/jpeg", "image/png", "image/webp"].includes(fileType)) return json({ error: "invalid_image" }, 400);
      const ext = fileType === "image/png" ? "png" : fileType === "image/webp" ? "webp" : "jpg";
      const path = `${eventId}/${crypto.randomUUID()}.${ext}`;
      const { error: uploadError } = await db.storage.from("event-stories").upload(path, bytes, { contentType: fileType, upsert: false });
      if (uploadError) throw uploadError;
      const expires = new Date(Math.min(Date.now() + 86400000, new Date(event.expires_at).getTime())).toISOString();
      const { data, error } = await db.from("event_stories").insert({ event_id: eventId, author_id: user.uid, author_name: user.name, image_path: path, expires_at: expires }).select().single();
      if (error) throw error;
      return json({ story: data }, 201);
    }

    if (req.method === "DELETE" && url.pathname.endsWith("/story")) {
      const storyId = String(url.searchParams.get("story_id") || "");
      const { data: story, error: storyError } = await db.from("event_stories")
        .select("id,author_id,image_path").eq("id", storyId).maybeSingle();
      if (storyError) throw storyError;
      if (!story) return json({ error: "story_not_found" }, 404);
      if (story.author_id !== user.uid) return json({ error: "not_story_owner" }, 403);
      const { error: deleteError } = await db.from("event_stories").delete().eq("id", story.id).eq("author_id", user.uid);
      if (deleteError) throw deleteError;
      await db.storage.from("event-stories").remove([story.image_path]);
      return json({ deleted: true });
    }

    if (req.method === "DELETE" && url.pathname.endsWith("/event-api")) {
      const eventId = String(url.searchParams.get("event_id") || "");
      const { data: event, error: eventError } = await db.from("user_events")
        .select("id,creator_id,event_stories(image_path)").eq("id", eventId).maybeSingle();
      if (eventError) throw eventError;
      if (!event) return json({ error: "event_not_found" }, 404);
      if (event.creator_id !== user.uid) return json({ error: "not_event_owner" }, 403);
      const { error: deleteError } = await db.from("user_events").delete().eq("id", event.id).eq("creator_id", user.uid);
      if (deleteError) throw deleteError;
      const paths = (event.event_stories || []).map((story: any) => story.image_path).filter(Boolean);
      if (paths.length) await db.storage.from("event-stories").remove(paths);
      return json({ deleted: true });
    }

    return json({ error: "not_found" }, 404);
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    return json({ error: message }, message.includes("token") ? 401 : 500);
  }
});
