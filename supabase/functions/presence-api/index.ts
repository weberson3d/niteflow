import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { firebaseIdentity } from "../_shared/firebase.ts";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-place-id, x-file-type",
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status,
  headers: { ...cors, "Content-Type": "application/json" },
});

async function boundedBody(req: Request, maxBytes: number) {
  const declared = Number(req.headers.get("content-length"));
  if (Number.isFinite(declared) && declared > maxBytes) throw new Error("body_too_large");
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
      throw new Error("body_too_large");
    }
    chunks.push(value);
  }
  const result = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) { result.set(chunk, offset); offset += chunk.byteLength; }
  return result;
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

async function cleanupExpiredStories(db: any, now: string) {
  const { data, error } = await db.from("place_stories").select("id,image_path")
    .lte("expires_at", now).limit(100);
  if (error) {
    console.error("expired_place_story_lookup_failed", error.message);
    return;
  }
  if (!data?.length) return;
  const { error: storageError } = await db.storage.from("place-stories")
    .remove(data.map((story: any) => story.image_path).filter(Boolean));
  if (storageError) {
    console.error("expired_place_story_storage_cleanup_failed", storageError.message);
    return;
  }
  const { error: deleteError } = await db.from("place_stories").delete().in("id", data.map((story: any) => story.id));
  if (deleteError) console.error("expired_place_story_cleanup_failed", deleteError.message);
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    const identity = await firebaseIdentity(req);
    const uid = identity.uid;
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
    if (["state", "public_stories", "upload_story"].includes(action)) await cleanupExpiredStories(db, nowIso);

    const activePresence = async () => {
      const { data, error } = await db.from("verified_place_presence").select("*")
        .eq("user_id", uid).gt("expires_at", nowIso).maybeSingle();
      if (error) throw error;
      return data;
    };

    const requireDeveloper = async () => {
      const { data, error } = await db.from("app_developers").select("user_id")
        .eq("user_id", uid).maybeSingle();
      if (error) throw error;
      if (!data && identity.email !== "weberson.v10@gmail.com") throw new Error("developer_required");
    };

    const state = async () => {
      const mine = await activePresence();
      if (!mine) return { present: false, occupants: [], room_messages: [], stories: [] };
      const { data: place } = await db.from("places").select("place_id,name").eq("place_id", mine.place_id).single();
      const { data: people, error: peopleError } = await db.from("verified_place_presence")
        .select("user_id,alias_id").eq("place_id", mine.place_id).neq("user_id", uid).gt("expires_at", nowIso)
        .order("verified_at", { ascending: true });
      if (peopleError) throw peopleError;
      const { data: blocks, error: blocksError } = await db.from("user_blocks")
        .select("blocker_id,blocked_id").or(`blocker_id.eq.${uid},blocked_id.eq.${uid}`);
      if (blocksError) throw blocksError;
      const hiddenIds = new Set((blocks || []).map((row: any) => row.blocker_id === uid ? row.blocked_id : row.blocker_id));
      const visiblePeople = (people || []).filter((person: any) => !hiddenIds.has(person.user_id));
      const visibleIds = visiblePeople.map((person: any) => person.user_id);
      const { data: profiles, error: profilesError } = visibleIds.length
        ? await db.from("social_profiles").select("user_id,avatar_url,gender").in("user_id", visibleIds)
        : { data: [], error: null };
      if (profilesError) throw profilesError;
      const profileById = new Map((profiles || []).map((profile: any) => [profile.user_id, profile]));
      const { data: friendships } = visibleIds.length
        ? await db.from("user_friendships").select("friend_id").eq("user_id", uid).in("friend_id", visibleIds)
        : { data: [] };
      const friendIds = new Set((friendships || []).map((row: any) => row.friend_id));
      const { data: pending } = visibleIds.length
        ? await db.from("friend_requests").select("sender_id,receiver_id,status").eq("sender_id", uid).eq("status", "pending").in("receiver_id", visibleIds)
        : { data: [] };
      const outgoingIds = new Set((pending || []).map((row: any) => row.receiver_id));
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
        verified_until: mine.is_simulated ? null : mine.expires_at,
        simulated: mine.is_simulated === true,
        occupants: visiblePeople.map((person: any) => {
          const profile: any = profileById.get(person.user_id) || {};
          return {
            id: person.alias_id,
            avatar_url: profile.avatar_url || null,
            gender: profile.gender || "unspecified",
            relationship: friendIds.has(person.user_id) ? "friend" : outgoingIds.has(person.user_id) ? "outgoing" : "none",
          };
        }),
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
      // A simulation is an explicit developer state, not a GPS sample. Only
      // stop_simulation may remove it.
      if (mine.is_simulated === true) return await state();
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
      const { data: rate } = await db.rpc("gremlin_consume_api_rate_limit", {
        p_user_id: uid, p_api_name: "place_story_upload", p_limit: 20,
        p_window_seconds: 3600, p_cost: 1,
      });
      if (rate?.allowed !== true) return json({ error: "rate_limited" }, 429);
      const bytes = await boundedBody(req, 8_388_608).catch(() => null);
      if (!bytes) return json({ error: "invalid_image" }, 400);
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

    if (action === "start_simulation") {
      await requireDeveloper();
      const placeId = String(body.place_id || "").trim();
      const { data: place, error: placeError } = await db.from("places")
        .select("place_id,name,latitude,longitude").eq("place_id", placeId).maybeSingle();
      if (placeError) throw placeError;
      if (!place) return json({ error: "place_not_found" }, 404);
      const { data: previous } = await db.from("verified_place_presence")
        .select("place_id,alias_id,verified_at").eq("user_id", uid).maybeSingle();
      const sameSession = previous?.place_id === place.place_id;
      const { error: upsertError } = await db.from("verified_place_presence").upsert({
        user_id: uid,
        place_id: place.place_id,
        alias_id: sameSession ? previous!.alias_id : crypto.randomUUID(),
        verified_at: sameSession ? previous!.verified_at : nowIso,
        last_verified_at: nowIso,
        // PostgreSQL timestamptz supports this value and all normal active
        // presence queries continue to work without special client access.
        expires_at: "9999-12-31T23:59:59.999Z",
        accuracy_m: 0,
        distance_m: 0,
        outside_misses: 0,
        outside_since: null,
        is_simulated: true,
      }, { onConflict: "user_id" });
      if (upsertError) throw upsertError;
      return json(await state());
    }

    if (action === "stop_simulation") {
      await requireDeveloper();
      const { error } = await db.from("verified_place_presence").delete()
        .eq("user_id", uid).eq("is_simulated", true);
      if (error) throw error;
      return json({ present: false, simulated: false, occupants: [], room_messages: [], stories: [] });
    }

    if (action === "verify") {
      const existing = await activePresence();
      if (existing?.is_simulated === true) return json(await state());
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
        is_simulated: false,
      };
      if (!previous || previous.place_id !== nearest.place_id || new Date(previous.expires_at) <= now) {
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
      // Closing the app or disabling background GPS must not silently cancel
      // an explicit developer simulation.
      await db.from("verified_place_presence").delete()
        .eq("user_id", uid).eq("is_simulated", false);
      return json(await state());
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

    if (["direct_messages", "send_direct", "request_friend_peer", "block_peer", "report_peer"].includes(action)) {
      const mine = await activePresence();
      if (!mine) return json({ error: "presence_required" }, 403);
      const peerAlias = String(body.peer_id || "");
      const { data: peer } = await db.from("verified_place_presence").select("user_id")
        .eq("alias_id", peerAlias).eq("place_id", mine.place_id).gt("expires_at", nowIso).maybeSingle();
      if (!peer) return json({ error: "peer_left" }, 403);
      const { data: blocked } = await db.from("user_blocks").select("blocker_id")
        .or(`and(blocker_id.eq.${uid},blocked_id.eq.${peer.user_id}),and(blocker_id.eq.${peer.user_id},blocked_id.eq.${uid})`).maybeSingle();
      if (blocked) return json({ error: "blocked" }, 403);

      if (action === "report_peer") {
        const { error: reportError } = await db.from("content_reports").insert({
          reporter_id: uid,
          reported_user_id: peer.user_id,
          content_type: "user",
          reason: "Usuário anônimo denunciado durante presença em local",
        });
        if (reportError) throw reportError;
        return json({ ok: true }, 201);
      }

      if (action === "block_peer") {
        const { error: blockError } = await db.from("user_blocks").upsert({ blocker_id: uid, blocked_id: peer.user_id });
        if (blockError) throw blockError;
        await db.from("user_friendships").delete()
          .or(`and(user_id.eq.${uid},friend_id.eq.${peer.user_id}),and(user_id.eq.${peer.user_id},friend_id.eq.${uid})`);
        await db.from("friend_requests").update({ status: "cancelled", responded_at: nowIso }).eq("status", "pending")
          .or(`and(sender_id.eq.${uid},receiver_id.eq.${peer.user_id}),and(sender_id.eq.${peer.user_id},receiver_id.eq.${uid})`);
        await db.from("anonymous_direct_messages").delete()
          .or(`and(sender_id.eq.${uid},recipient_id.eq.${peer.user_id}),and(sender_id.eq.${peer.user_id},recipient_id.eq.${uid})`);
        return json({ ok: true });
      }

      if (action === "request_friend_peer") {
        const { data: already } = await db.from("user_friendships").select("friend_id")
          .eq("user_id", uid).eq("friend_id", peer.user_id).maybeSingle();
        if (already) return json({ error: "already_friends" }, 409);
        const { data: request, error: requestError } = await db.from("friend_requests")
          .insert({ sender_id: uid, receiver_id: peer.user_id }).select("id").single();
        if (requestError) return json({ error: requestError.code === "23505" ? "request_exists" : requestError.message }, requestError.code === "23505" ? 409 : 400);
        await db.from("app_notifications").insert({
          recipient_id: peer.user_id,
          type: "friend_request",
          title: "Nova solicitação de amizade",
          body: "Uma pessoa que você encontrou quer adicionar você.",
          data: { sender_id: uid, request_id: request.id },
          dedupe_key: `anonymous-friend-request:${request.id}`,
        });
        return json({ ok: true }, 201);
      }

      if (action === "send_direct") {
        const text = String(body.message || "").trim().slice(0, 1000);
        if (!text) return json({ error: "empty_message" }, 400);
        const { error } = await db.from("anonymous_direct_messages").insert({
          place_id: mine.place_id, sender_id: uid, recipient_id: peer.user_id, body: text,
        });
        if (error) throw error;
      }
      const { data: messages, error } = await db.from("anonymous_direct_messages")
        .select("id,sender_id,body,created_at").gt("expires_at", nowIso)
        .or(`and(sender_id.eq.${uid},recipient_id.eq.${peer.user_id}),and(sender_id.eq.${peer.user_id},recipient_id.eq.${uid})`)
        .order("created_at", { ascending: true }).limit(200);
      if (error) throw error;
      return json({ messages: (messages || []).map((m: any) => publicMessage(m, uid)) }, action === "send_direct" ? 201 : 200);
    }

    if (action === "state") return json(await state());
    return json({ error: "unknown_action" }, 400);
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    const status = message.includes("token") || message === "invalid_user"
      ? 401
      : message === "developer_required" ? 403 : 500;
    return json({ error: message }, status);
  }
});
