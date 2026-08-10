import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { firebaseIdentity } from "../_shared/firebase.ts";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, content-type, x-event-id, x-latitude, x-longitude, x-file-type",
};

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status,
  headers: { ...cors, "Content-Type": "application/json" },
});

async function boundedBody(req: Request, maxBytes: number): Promise<Uint8Array> {
  const contentLength = Number(req.headers.get("content-length") || 0);
  if (contentLength > maxBytes) throw new Error("payload_too_large");
  if (!req.body) return new Uint8Array();
  const reader = req.body.getReader();
  const chunks: Uint8Array[] = [];
  let size = 0;
  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    size += value.byteLength;
    if (size > maxBytes) {
      await reader.cancel();
      throw new Error("payload_too_large");
    }
    chunks.push(value);
  }
  const body = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) {
    body.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return body;
}

async function boundedJson(req: Request): Promise<Record<string, unknown>> {
  try {
    const bytes = await boundedBody(req, 16_384);
    return JSON.parse(new TextDecoder().decode(bytes));
  } catch (error) {
    if (error instanceof Error && error.message === "payload_too_large") throw error;
    throw new Error("invalid_body");
  }
}

async function cleanupExpiredStories(db: any, now: string) {
  const { data, error } = await db.from("event_stories").select("id,image_path")
    .lte("expires_at", now).limit(100);
  if (error) {
    console.error("expired_event_story_lookup_failed", error.message);
    return;
  }
  if (!data?.length) return;
  const paths = data.map((story: any) => story.image_path).filter(Boolean);
  const { error: storageError } = await db.storage.from("event-stories").remove(paths);
  if (storageError) {
    console.error("expired_event_story_storage_cleanup_failed", storageError.message);
    return;
  }
  const { error: deleteError } = await db.from("event_stories").delete().in("id", data.map((story: any) => story.id));
  if (deleteError) console.error("expired_event_story_cleanup_failed", deleteError.message);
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
    const user = await firebaseIdentity(req);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
    const url = new URL(req.url);

    if (req.method === "GET") {
      const lat = Number(url.searchParams.get("lat"));
      const lng = Number(url.searchParams.get("lng"));
      if (!Number.isFinite(lat) || !Number.isFinite(lng) || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
        return json({ error: "location_required" }, 400);
      }
      const requestedLimit = Number(url.searchParams.get("limit") || 50);
      const limit = Number.isInteger(requestedLimit) ? Math.min(Math.max(requestedLimit, 1), 100) : 50;
      const before = url.searchParams.get("before");
      if (before && !Number.isFinite(Date.parse(before))) return json({ error: "invalid_cursor" }, 400);
      const now = new Date().toISOString();
      await cleanupExpiredStories(db, now);
      const { data: links, error: linkError } = await db.from("user_friendships").select("friend_id").eq("user_id", user.uid);
      if (linkError) throw linkError;
      const allowedPrivate = [user.uid, ...(links || []).map((it) => it.friend_id)];
      const latitudeDelta = 20_000 / 111_320;
      const longitudeDelta = Math.min(180, 20_000 / (111_320 * Math.max(.01, Math.cos(lat * Math.PI / 180))));
      let publicQuery = db.from("user_events").select("*").eq("visibility", "public")
        .gt("expires_at", now).gte("latitude", lat - latitudeDelta).lte("latitude", lat + latitudeDelta)
        .order("created_at", { ascending: false }).limit(limit + 1);
      if (longitudeDelta < 180) {
        const minimumLongitude = lng - longitudeDelta;
        const maximumLongitude = lng + longitudeDelta;
        if (minimumLongitude < -180) {
          publicQuery = publicQuery.or(`longitude.gte.${minimumLongitude + 360},longitude.lte.${maximumLongitude}`);
        } else if (maximumLongitude > 180) {
          publicQuery = publicQuery.or(`longitude.gte.${minimumLongitude},longitude.lte.${maximumLongitude - 360}`);
        } else {
          publicQuery = publicQuery.gte("longitude", minimumLongitude).lte("longitude", maximumLongitude);
        }
      }
      let privateQuery = db.from("user_events").select("*").eq("visibility", "private")
        .in("creator_id", allowedPrivate).gt("expires_at", now)
        .order("created_at", { ascending: false }).limit(limit + 1);
      if (before) {
        publicQuery = publicQuery.lt("created_at", before);
        privateQuery = privateQuery.lt("created_at", before);
      }
      const [publicResult, privateResult] = await Promise.all([publicQuery, privateQuery]);
      if (publicResult.error) throw publicResult.error;
      if (privateResult.error) throw privateResult.error;
      const candidates = [...new Map([...(publicResult.data || []), ...(privateResult.data || [])]
        .filter((event) => event.visibility === "private" || meters(lat, lng, event.latitude, event.longitude) <= 20_000)
        .map((event) => [event.id, event])).values()]
        .sort((a, b) => String(b.created_at).localeCompare(String(a.created_at)));
      const page = candidates.slice(0, limit);
      const eventIds = page.map((event) => event.id);
      const { data: stories, error: storyError } = eventIds.length
        ? await db.from("event_stories").select("*").in("event_id", eventIds).gt("expires_at", now)
          .order("created_at", { ascending: false }).limit(500)
        : { data: [], error: null };
      if (storyError) throw storyError;
      const storiesByEvent = new Map<string, any[]>();
      for (const story of stories || []) {
        const eventStories = storiesByEvent.get(story.event_id) || [];
        if (eventStories.length < 20) eventStories.push(story);
        storiesByEvent.set(story.event_id, eventStories);
      }
      const events = await Promise.all(page.map(async (event) => ({
        ...event,
        event_stories: await Promise.all((storiesByEvent.get(event.id) || []).map(async (story: any) => {
            const signed = await db.storage.from("event-stories").createSignedUrl(story.image_path, 3600);
            return { ...story, image_url: signed.data?.signedUrl || "", owned_by_me: story.author_id === user.uid };
          })),
      })));
      return json({
        events,
        has_more: candidates.length > limit || (publicResult.data || []).length > limit || (privateResult.data || []).length > limit,
        next_cursor: events.length === limit ? events.at(-1)?.created_at || null : null,
      });
    }

    if (req.method === "POST" && url.pathname.endsWith("/event-api")) {
      const { data: rate } = await db.rpc("gremlin_consume_api_rate_limit", {
        p_user_id: user.uid, p_api_name: "event_create", p_limit: 20,
        p_window_seconds: 86400, p_cost: 1,
      });
      if (rate?.allowed !== true) return json({ error: "rate_limited" }, 429);
      const body = await boundedJson(req);
      const visibility = body.visibility === "private" ? "private" : "public";
      const hours = visibility === "public" ? 24 : Math.max(1, Math.min(24, Number(body.validity_hours) || 1));
      const lat = Number(body.latitude), lng = Number(body.longitude);
      if (!String(body.title || "").trim() || !Number.isFinite(lat) || !Number.isFinite(lng) || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
        return json({ error: "invalid_event" }, 400);
      }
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
      const { data: rate } = await db.rpc("gremlin_consume_api_rate_limit", {
        p_user_id: user.uid, p_api_name: "event_story_upload", p_limit: 20,
        p_window_seconds: 3600, p_cost: 1,
      });
      if (rate?.allowed !== true) return json({ error: "rate_limited" }, 429);
      const eventId = req.headers.get("x-event-id") || "";
      const lat = Number(req.headers.get("x-latitude")), lng = Number(req.headers.get("x-longitude"));
      const fileType = req.headers.get("x-file-type") || "image/jpeg";
      const { data: event, error: eventError } = await db.from("user_events").select("*").eq("id", eventId).gt("expires_at", new Date().toISOString()).single();
      if (eventError || !event) return json({ error: "event_not_found" }, 404);
      if (!Number.isFinite(lat) || !Number.isFinite(lng) || meters(lat, lng, event.latitude, event.longitude) > 80) return json({ error: "too_far" }, 403);
      const bytes = await boundedBody(req, 8_388_608);
      if (!bytes.length || bytes.length > 8388608 || !["image/jpeg", "image/png", "image/webp"].includes(fileType)) return json({ error: "invalid_image" }, 400);
      const ext = fileType === "image/png" ? "png" : fileType === "image/webp" ? "webp" : "jpg";
      const path = `${eventId}/${crypto.randomUUID()}.${ext}`;
      const { error: uploadError } = await db.storage.from("event-stories").upload(path, bytes, { contentType: fileType, upsert: false });
      if (uploadError) throw uploadError;
      const expires = new Date(Math.min(Date.now() + 86400000, new Date(event.expires_at).getTime())).toISOString();
      const { data, error } = await db.from("event_stories").insert({ event_id: eventId, author_id: user.uid, author_name: user.name, image_path: path, expires_at: expires }).select().single();
      if (error) {
        await db.storage.from("event-stories").remove([path]);
        throw error;
      }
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
    const status = message.includes("token") ? 401 : message === "payload_too_large" ? 413 : message === "invalid_body" ? 400 : 500;
    return json({ error: message }, status);
  }
});
