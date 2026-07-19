import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const FIREBASE_WEB_API_KEY = "AIzaSyC2zq58NsiDheJzyM4fAUsMmGYemLBbysI";
const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-place-id, x-file-type",
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status,
  headers: { ...cors, "Content-Type": "application/json" },
});

async function firebaseUid(req: Request): Promise<string> {
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) throw new Error("missing_token");
  const response = await fetch(
    `https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${FIREBASE_WEB_API_KEY}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken: token }),
    },
  );
  if (!response.ok) throw new Error("invalid_token");
  const account = (await response.json()).users?.[0];
  if (!account?.localId) throw new Error("invalid_user");
  return String(account.localId);
}

function distanceMeters(aLat: number, aLng: number, bLat: number, bLng: number) {
  const rad = Math.PI / 180;
  const dLat = (bLat - aLat) * rad;
  const dLng = (bLng - aLng) * rad;
  const x = Math.sin(dLat / 2) ** 2 + Math.cos(aLat * rad) * Math.cos(bLat * rad) * Math.sin(dLng / 2) ** 2;
  return 6371000 * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x));
}

function isOpenNow(place: any, now: Date) {
  if (place.business_status && place.business_status !== "OPERATIONAL") return false;
  const live = Array.isArray(place.place_live_movement)
    ? place.place_live_movement[0]
    : place.place_live_movement;
  if (live?.has_live_data === true && live?.is_live_open !== false &&
      (!live.valid_until || new Date(live.valid_until) > now)) return true;
  const periods = place.regular_opening_hours?.periods;
  if (!Array.isArray(periods) || !periods.length) return false;
  const offsetMs = Number(place.utc_offset_minutes || 0) * 60_000;
  const local = new Date(now.getTime() + offsetMs);
  const currentMinute = local.getUTCDay() * 1440 + local.getUTCHours() * 60 + local.getUTCMinutes();
  const minuteOfWeek = (value: any) => Number(value?.day || 0) * 1440 + Number(value?.hour || 0) * 60 + Number(value?.minute || 0);
  return periods.some((period: any) => {
    if (!period?.open) return false;
    const openMinute = minuteOfWeek(period.open);
    if (!period.close) return true;
    let closeMinute = minuteOfWeek(period.close);
    if (closeMinute <= openMinute) closeMinute += 10080;
    return (currentMinute >= openMinute && currentMinute < closeMinute) ||
      (currentMinute + 10080 >= openMinute && currentMinute + 10080 < closeMinute);
  });
}

function publicMessage(row: any, uid: string) {
  return {
    id: row.id,
    from_me: row.sender_id === uid,
    body: row.body,
    created_at: row.created_at,
  };
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    const uid = await firebaseUid(req);
    const db = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
      { auth: { persistSession: false } },
    );
    const url = new URL(req.url);
    const isStoryUpload = req.method === "POST" && url.pathname.endsWith("/story");
    const body = req.method === "POST" && !isStoryUpload ? await req.json() : {};
    const action = isStoryUpload ? "upload_story" : String(body.action || (req.method === "GET" ? "state" : ""));
    const now = new Date();
    const nowIso = now.toISOString();

    const activePresence = async () => {
      const { data, error } = await db.from("verified_place_presence").select("*")
        .eq("user_id", uid).gt("expires_at", nowIso).maybeSingle();
      if (error) throw error;
      return data;
    };

    const state = async () => {
      const mine = await activePresence();
      if (!mine) return { present: false, occupants: [], room_messages: [], stories: [] };
      const { data: place } = await db.from("places").select("place_id,name").eq("place_id", mine.place_id).single();
      const { data: people, error: peopleError } = await db.from("verified_place_presence")
        .select("alias_id").eq("place_id", mine.place_id).neq("user_id", uid).gt("expires_at", nowIso)
        .order("verified_at", { ascending: true });
      if (peopleError) throw peopleError;
      const { data: messages, error: messageError } = await db.from("place_chat_messages")
        .select("id,sender_id,body,created_at").eq("place_id", mine.place_id)
        .order("created_at", { ascending: true }).limit(200);
      if (messageError) throw messageError;
      const { data: stories, error: storyError } = await db.from("place_stories")
        .select("id,author_id,image_path,created_at").eq("place_id", mine.place_id).gt("expires_at", nowIso)
        .order("created_at", { ascending: false }).limit(100);
      if (storyError) throw storyError;
      const publicStories = await Promise.all((stories || []).map(async (story: any) => {
        const signed = await db.storage.from("place-stories").createSignedUrl(story.image_path, 3600);
        return { id: story.id, image_url: signed.data?.signedUrl || "", created_at: story.created_at, owned_by_me: story.author_id === uid };
      }));
      return {
        present: true,
        place_id: mine.place_id,
        place_name: place?.name || "Local",
        verified_until: mine.expires_at,
        occupants: (people || []).map((p: any) => ({ id: p.alias_id, label: "Pessoa anônima" })),
        room_messages: (messages || []).map((m: any) => publicMessage(m, uid)),
        stories: publicStories,
      };
    };

    // GPS can briefly jump or the ranked list can be refreshing. A single
    // negative sample must not tear down a valid session. Three consecutive
    // misses are required; any valid fix resets the counter immediately.
    const registerMiss = async (reason: string) => {
      const mine = await activePresence();
      if (!mine) return { ...(await state()), reason };
      const misses = Number(mine.outside_misses || 0) + 1;
      if (misses >= 3) {
        await db.from("verified_place_presence").delete().eq("user_id", uid);
        return { ...(await state()), reason };
      }
      const { error } = await db.from("verified_place_presence").update({
        outside_misses: misses,
        outside_since: mine.outside_since || nowIso,
      }).eq("user_id", uid);
      if (error) throw error;
      return { ...(await state()), reason: `${reason}_pending`, miss_count: misses };
    };

    if (action === "public_stories") {
      const placeIds = Array.isArray(body.place_ids)
        ? [...new Set(body.place_ids.map(String).filter(Boolean))].slice(0, 200)
        : [];
      if (!placeIds.length) return json({ stories: [] });
      const { data: places, error: placeError } = await db.from("places")
        .select("place_id,name").in("place_id", placeIds);
      if (placeError) throw placeError;
      const names = new Map((places || []).map((place: any) => [place.place_id, place.name]));
      const { data: stories, error: storyError } = await db.from("place_stories")
        .select("id,place_id,author_id,image_path,created_at").in("place_id", placeIds)
        .gt("expires_at", nowIso).order("created_at", { ascending: false }).limit(200);
      if (storyError) throw storyError;
      const publicStories = await Promise.all((stories || []).map(async (story: any) => {
        const signed = await db.storage.from("place-stories").createSignedUrl(story.image_path, 3600);
        return {
          id: story.id,
          place_id: story.place_id,
          place_name: names.get(story.place_id) || "Local",
          image_url: signed.data?.signedUrl || "",
          created_at: story.created_at,
          owned_by_me: story.author_id === uid,
        };
      }));
      return json({ stories: publicStories });
    }

    if (action === "upload_story") {
      const mine = await activePresence();
      if (!mine) return json({ error: "presence_required" }, 403);
      if (String(req.headers.get("x-place-id") || "") !== mine.place_id) {
        return json({ error: "place_mismatch" }, 403);
      }
      const fileType = req.headers.get("x-file-type") || "image/jpeg";
      const bytes = new Uint8Array(await req.arrayBuffer());
      if (!bytes.length || bytes.length > 8388608 || !["image/jpeg", "image/png", "image/webp"].includes(fileType)) {
        return json({ error: "invalid_image" }, 400);
      }
      const ext = fileType === "image/png" ? "png" : fileType === "image/webp" ? "webp" : "jpg";
      const path = `${mine.place_id}/${crypto.randomUUID()}.${ext}`;
      const { error: uploadError } = await db.storage.from("place-stories")
        .upload(path, bytes, { contentType: fileType, upsert: false });
      if (uploadError) throw uploadError;
      const { error: insertError } = await db.from("place_stories").insert({
        place_id: mine.place_id,
        author_id: uid,
        image_path: path,
      });
      if (insertError) {
        await db.storage.from("place-stories").remove([path]);
        throw insertError;
      }
      return json(await state(), 201);
    }

    if (action === "delete_story") {
      const storyId = String(body.story_id || "");
      const { data: story, error: storyError } = await db.from("place_stories")
        .select("id,place_id,author_id,image_path").eq("id", storyId).maybeSingle();
      if (storyError) throw storyError;
      if (!story) return json({ error: "story_not_found" }, 404);
      if (story.author_id !== uid) return json({ error: "not_story_owner" }, 403);
      const { error: deleteError } = await db.from("place_stories").delete().eq("id", story.id).eq("author_id", uid);
      if (deleteError) throw deleteError;
      await db.storage.from("place-stories").remove([story.image_path]);
      return json(await state());
    }

    if (action === "verify") {
      const lat = Number(body.latitude);
      const lng = Number(body.longitude);
      const accuracy = Number(body.accuracy_m);
      const capturedAt = new Date(String(body.captured_at || ""));
      if (![lat, lng, accuracy].every(Number.isFinite) || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
        return json({ error: "invalid_location" }, 400);
      }
      if (accuracy < 0 || accuracy > 100) return json({ error: "low_accuracy" }, 422);
      if (!Number.isFinite(capturedAt.getTime()) || Math.abs(now.getTime() - capturedAt.getTime()) > 120_000) {
        return json({ error: "stale_location" }, 422);
      }
      const eligiblePlaceIds = Array.isArray(body.eligible_place_ids)
        ? [...new Set(body.eligible_place_ids.map(String).filter(Boolean))].slice(0, 50)
        : [];
      // The app sends the exact final result of the open/best-nearby ranking.
      // Presence can never select a closed/hidden catalogue row outside it.
      if (!eligiblePlaceIds.length) {
        return json(await registerMiss("no_eligible_open_place"));
      }
      const { data: places, error } = await db.from("places")
        .select("place_id,name,latitude,longitude,business_status,regular_opening_hours,utc_offset_minutes,place_live_movement(has_live_data,is_live_open,valid_until)")
        .in("place_id", eligiblePlaceIds)
        .gte("latitude", lat - .002).lte("latitude", lat + .002)
        .gte("longitude", lng - .002).lte("longitude", lng + .002);
      if (error) throw error;
      const nearest = (places || []).filter((p: any) => isOpenNow(p, now)).map((p: any) => ({
        ...p,
        distance: distanceMeters(lat, lng, Number(p.latitude), Number(p.longitude)),
      })).sort((a: any, b: any) => a.distance - b.distance)[0];
      // Accuracy can add at most 25 m; a very imprecise fix never expands access broadly.
      const allowedRadius = 75 + Math.min(accuracy, 25);
      if (!nearest || nearest.distance > allowedRadius) {
        return json(await registerMiss("outside_place"));
      }
      const { data: previous } = await db.from("verified_place_presence").select("place_id,alias_id,verified_at,expires_at")
        .eq("user_id", uid).maybeSingle();
      const row: Record<string, unknown> = {
        user_id: uid,
        place_id: nearest.place_id,
        last_verified_at: nowIso,
        expires_at: new Date(now.getTime() + 120_000).toISOString(),
        accuracy_m: accuracy,
        distance_m: nearest.distance,
        outside_misses: 0,
        outside_since: null,
      };
      if (previous?.place_id !== nearest.place_id || new Date(previous.expires_at) <= now) {
        row.alias_id = crypto.randomUUID();
        row.verified_at = nowIso;
      } else {
        // Upsert is implemented as INSERT .. ON CONFLICT UPDATE; explicitly
        // retain these fields so the anonymous identity does not rotate on
        // every heartbeat while the same presence session is active.
        row.alias_id = previous.alias_id;
        row.verified_at = previous.verified_at;
      }
      const { error: upsertError } = await db.from("verified_place_presence").upsert(row, { onConflict: "user_id" });
      if (upsertError) throw upsertError;
      return json(await state());
    }

    if (action === "leave") {
      await db.from("verified_place_presence").delete().eq("user_id", uid);
      return json({ present: false, occupants: [], room_messages: [] });
    }

    if (action === "send_room") {
      const mine = await activePresence();
      if (!mine) return json({ error: "presence_required" }, 403);
      const text = String(body.message || "").trim().slice(0, 1000);
      if (!text) return json({ error: "empty_message" }, 400);
      const { error } = await db.from("place_chat_messages").insert({ place_id: mine.place_id, sender_id: uid, body: text });
      if (error) throw error;
      return json(await state(), 201);
    }

    if (action === "direct_messages" || action === "send_direct") {
      const mine = await activePresence();
      if (!mine) return json({ error: "presence_required" }, 403);
      const peerAlias = String(body.peer_id || "");
      const { data: peer } = await db.from("verified_place_presence").select("user_id")
        .eq("alias_id", peerAlias).eq("place_id", mine.place_id).gt("expires_at", nowIso).maybeSingle();
      if (!peer) return json({ error: "peer_left" }, 403);
      if (action === "send_direct") {
        const text = String(body.message || "").trim().slice(0, 1000);
        if (!text) return json({ error: "empty_message" }, 400);
        const { error } = await db.from("anonymous_direct_messages").insert({
          place_id: mine.place_id, sender_id: uid, recipient_id: peer.user_id, body: text,
        });
        if (error) throw error;
      }
      const { data: messages, error } = await db.from("anonymous_direct_messages")
        .select("id,sender_id,body,created_at").eq("place_id", mine.place_id)
        .or(`and(sender_id.eq.${uid},recipient_id.eq.${peer.user_id}),and(sender_id.eq.${peer.user_id},recipient_id.eq.${uid})`)
        .order("created_at", { ascending: true }).limit(200);
      if (error) throw error;
      return json({ messages: (messages || []).map((m: any) => publicMessage(m, uid)) }, action === "send_direct" ? 201 : 200);
    }

    if (action === "state") return json(await state());
    return json({ error: "unknown_action" }, 400);
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    return json({ error: message }, message.includes("token") || message === "invalid_user" ? 401 : 500);
  }
});
