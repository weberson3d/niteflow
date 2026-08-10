import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { firebaseIdentity } from "../_shared/firebase.ts";

const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
  try {
    const { uid } = await firebaseIdentity(req);
    const body = await req.json();
    if (body.action !== "delete_my_data") return json({ error: "unknown_action" }, 400);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, { auth: { persistSession: false } });

    const { data: placeStories } = await db.from("place_stories").select("image_path").eq("author_id", uid);
    if (placeStories?.length) await db.storage.from("place-stories").remove(placeStories.map((story) => story.image_path));
    const { data: eventStories } = await db.from("event_stories").select("image_path").eq("author_id", uid);
    const { data: myEvents } = await db.from("user_events").select("id").eq("creator_id", uid);
    const eventIds = (myEvents || []).map((event) => event.id);
    const { data: eventOwnedStories } = eventIds.length
      ? await db.from("event_stories").select("image_path").in("event_id", eventIds)
      : { data: [] };
    const eventStoryPaths = [...new Set([...(eventStories || []), ...(eventOwnedStories || [])]
      .map((story) => story.image_path).filter(Boolean))];
    if (eventStoryPaths.length) await db.storage.from("event-stories").remove(eventStoryPaths);
    if (eventIds.length) await db.from("event_stories").delete().in("event_id", eventIds);

    const deletes = [
      db.from("app_notifications").delete().eq("recipient_id", uid),
      db.from("verified_place_presence").delete().eq("user_id", uid),
      db.from("place_stories").delete().eq("author_id", uid),
      db.from("event_stories").delete().eq("author_id", uid),
      db.from("user_events").delete().eq("creator_id", uid),
      db.from("anonymous_direct_messages").delete().or(`sender_id.eq.${uid},recipient_id.eq.${uid}`),
      db.from("place_chat_messages").delete().eq("sender_id", uid),
      db.from("friend_messages").delete().or(`sender_id.eq.${uid},recipient_id.eq.${uid}`),
      db.from("user_friendships").delete().or(`user_id.eq.${uid},friend_id.eq.${uid}`),
      db.from("friend_requests").delete().or(`sender_id.eq.${uid},receiver_id.eq.${uid}`),
      db.from("user_blocks").delete().or(`blocker_id.eq.${uid},blocked_id.eq.${uid}`),
      db.from("content_reports").delete().eq("reporter_id", uid),
      db.from("app_developers").delete().eq("user_id", uid),
      db.from("social_profiles").delete().eq("user_id", uid),
    ];
    const results = await Promise.all(deletes);
    const failed = results.find((result) => result.error);
    if (failed?.error) throw failed.error;
    return json({ deleted: true });
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    return json({ error: message }, message.includes("token") ? 401 : 500);
  }
});
