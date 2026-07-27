import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const FIREBASE_WEB_API_KEY = "AIzaSyC2zq58NsiDheJzyM4fAUsMmGYemLBbysI";
const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
};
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
  return {
    uid: String(account.localId),
    name: String(account.displayName || account.email?.split("@")[0] || "Usuário"),
    email: String(account.email || ""),
    picture: account.photoUrl ? String(account.photoUrl) : null,
  };
}

function slug(value: string) {
  return value.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase()
    .replace(/[^a-z0-9._]/g, "").replace(/^[._]+|[._]+$/g, "").slice(0, 20) || "niteflow";
}

async function notify(db: ReturnType<typeof createClient>, recipientId: string, type: string, title: string, body: string, data: Record<string, unknown>, dedupeKey: string) {
  const { error } = await db.from("app_notifications").insert({
    recipient_id: recipientId,
    type,
    title,
    body,
    data,
    dedupe_key: dedupeKey,
  });
  // A chave única torna a geração idempotente em reenvios do cliente.
  if (error && error.code !== "23505") throw error;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    const auth = await firebaseUser(req);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
    const url = new URL(req.url);

    const { data: existing } = await db.from("social_profiles").select("*").eq("user_id", auth.uid).maybeSingle();
    if (!existing) {
      const base = slug(auth.email.split("@")[0] || auth.name);
      const username = `${base.slice(0, 14)}.${auth.uid.slice(0, 5).toLowerCase()}`;
      const { error } = await db.from("social_profiles").insert({ user_id: auth.uid, username, display_name: auth.name, avatar_url: auth.picture });
      if (error) throw error;
    }

    if (req.method === "GET" && url.searchParams.has("messages_with")) {
      const friendId = url.searchParams.get("messages_with")!;
      const limit = Math.min(Math.max(Number(url.searchParams.get("limit") || 60), 20), 100);
      const before = url.searchParams.get("before");
      const { data: friendship } = await db.from("user_friendships").select("friend_id").eq("user_id", auth.uid).eq("friend_id", friendId).maybeSingle();
      if (!friendship) return json({ error: "not_friends" }, 403);
      let query = db.from("friend_messages").select("*")
        .or(`and(sender_id.eq.${auth.uid},recipient_id.eq.${friendId}),and(sender_id.eq.${friendId},recipient_id.eq.${auth.uid})`)
        .order("created_at", { ascending: false }).limit(limit + 1);
      if (before) query = query.lt("created_at", before);
      const { data, error } = await query;
      if (error) throw error;
      const rows = data || [];
      return json({ messages: rows.slice(0, limit).reverse(), has_more: rows.length > limit });
    }

    if (req.method === "GET" && url.searchParams.has("q")) {
      const q = String(url.searchParams.get("q") || "").trim().slice(0, 40);
      if (q.length < 2) return json({ users: [] });
      const { data: blocks } = await db.from("user_blocks").select("blocker_id,blocked_id").or(`blocker_id.eq.${auth.uid},blocked_id.eq.${auth.uid}`);
      const hidden = new Set((blocks || []).flatMap((b) => [b.blocker_id, b.blocked_id]));
      const { data, error } = await db.from("social_profiles").select("user_id,username,display_name,avatar_url,bio,last_seen_at")
        .eq("searchable", true).neq("user_id", auth.uid)
        .or(`username.ilike.%${q.replace(/[%_,]/g, "")}%,display_name.ilike.%${q.replace(/[%_,]/g, "")}%`).limit(20);
      if (error) throw error;
      const { data: friends } = await db.from("user_friendships").select("friend_id").eq("user_id", auth.uid);
      const friendIds = new Set((friends || []).map((f) => f.friend_id));
      const { data: pending } = await db.from("friend_requests").select("id,sender_id,receiver_id,status").eq("status", "pending").or(`sender_id.eq.${auth.uid},receiver_id.eq.${auth.uid}`);
      return json({ users: (data || []).filter((p) => !hidden.has(p.user_id)).map((p) => ({
        ...p,
        relationship: friendIds.has(p.user_id) ? "friend" : (pending || []).find((r) => r.sender_id === p.user_id || r.receiver_id === p.user_id)?.sender_id === auth.uid ? "outgoing" : (pending || []).some((r) => r.sender_id === p.user_id) ? "incoming" : "none",
      })) });
    }

    if (req.method === "GET") {
      const { data: me } = await db.from("social_profiles").select("*").eq("user_id", auth.uid).single();
      const { data: links, error: linksError } = await db.from("user_friendships").select("friend_id,created_at").eq("user_id", auth.uid);
      if (linksError) throw linksError;
      const ids = (links || []).map((l) => l.friend_id);
      const { data: profiles } = ids.length ? await db.from("social_profiles").select("user_id,username,display_name,avatar_url,bio,last_seen_at").in("user_id", ids) : { data: [] };
      const { data: requests, error: requestError } = await db.from("friend_requests").select("id,sender_id,receiver_id,created_at,status").eq("status", "pending").or(`sender_id.eq.${auth.uid},receiver_id.eq.${auth.uid}`).order("created_at", { ascending: false });
      if (requestError) throw requestError;
      const requestUserIds = [...new Set((requests || []).flatMap((r) => [r.sender_id, r.receiver_id]).filter((id) => id !== auth.uid))];
      const { data: requestProfiles } = requestUserIds.length ? await db.from("social_profiles").select("user_id,username,display_name,avatar_url,bio,last_seen_at").in("user_id", requestUserIds) : { data: [] };
      const profileById = new Map([...(profiles || []), ...(requestProfiles || [])].map((p) => [p.user_id, p]));
      const { data: unread } = await db.from("friend_messages").select("sender_id").eq("recipient_id", auth.uid).is("read_at", null);
      const unreadCount = (unread || []).reduce((acc: Record<string, number>, row) => ({ ...acc, [row.sender_id]: (acc[row.sender_id] || 0) + 1 }), {});
      const { data: recentMessages } = ids.length
        ? await db.from("friend_messages").select("sender_id,recipient_id,body,created_at")
            .or(`sender_id.eq.${auth.uid},recipient_id.eq.${auth.uid}`)
            .order("created_at", { ascending: false }).limit(500)
        : { data: [] };
      const latestByFriend = new Map<string, { sender_id: string; recipient_id: string; body: string; created_at: string }>();
      for (const message of recentMessages || []) {
        const otherId = message.sender_id === auth.uid ? message.recipient_id : message.sender_id;
        if (ids.includes(otherId) && !latestByFriend.has(otherId)) latestByFriend.set(otherId, message);
      }
      const { data: blockedLinks } = await db.from("user_blocks").select("blocked_id,created_at").eq("blocker_id", auth.uid).order("created_at", { ascending: false });
      const blockedIds = (blockedLinks || []).map((row) => row.blocked_id);
      const { data: blockedProfiles } = blockedIds.length
        ? await db.from("social_profiles").select("user_id,username,display_name,avatar_url,bio,last_seen_at").in("user_id", blockedIds)
        : { data: [] };
      return json({
        me,
        friends: (profiles || []).map((p) => {
          const latest = latestByFriend.get(p.user_id);
          return {
            ...p,
            unread_count: unreadCount[p.user_id] || 0,
            last_message: latest?.body || null,
            last_message_at: latest?.created_at || null,
            last_message_from_me: latest?.sender_id === auth.uid,
          };
        }),
        incoming: (requests || []).filter((r) => r.receiver_id === auth.uid).map((r) => ({ ...r, profile: profileById.get(r.sender_id) })),
        outgoing: (requests || []).filter((r) => r.sender_id === auth.uid).map((r) => ({ ...r, profile: profileById.get(r.receiver_id) })),
        blocked: blockedIds.map((id) => (blockedProfiles || []).find((profile) => profile.user_id === id)).filter(Boolean),
      });
    }

    if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
    const body = await req.json();
    const action = String(body.action || "");
    const target = String(body.user_id || "");
    const now = new Date().toISOString();

    if (action === "sync_profile") {
      const displayName = String(body.display_name || auth.name).trim().slice(0, 80) || auth.name;
      const bio = String(body.bio || "").trim().slice(0, 160);
      const avatar = body.avatar_url ? String(body.avatar_url).slice(0, 1000) : auth.picture;
      const requestedGender = String(body.gender || "unspecified");
      const gender = ["male", "female", "other", "unspecified"].includes(requestedGender) ? requestedGender : "unspecified";
      const { data, error } = await db.from("social_profiles").update({ display_name: displayName, bio, avatar_url: avatar, gender, last_seen_at: now, updated_at: now }).eq("user_id", auth.uid).select().single();
      if (error) throw error;
      return json({ profile: data });
    }
    if (action === "heartbeat") {
      await db.from("social_profiles").update({ last_seen_at: now }).eq("user_id", auth.uid);
      return json({ ok: true });
    }
    if (action === "mark_all_read") {
      const { error } = await db.from("friend_messages").update({ read_at: now })
        .eq("recipient_id", auth.uid).is("read_at", null);
      if (error) throw error;
      return json({ ok: true });
    }
    if (action === "report") {
      const contentType = String(body.content_type || "user");
      const contentId = body.content_id ? String(body.content_id).slice(0, 120) : null;
      const reason = String(body.reason || "").trim().slice(0, 500);
      if (!reason || reason.length < 3) return json({ error: "invalid_report" }, 400);
      if (!["user", "message", "story", "event"].includes(contentType)) return json({ error: "invalid_report" }, 400);
      if (contentType === "user" && (!target || target === auth.uid)) return json({ error: "invalid_target" }, 400);
      if (contentType !== "user" && !contentId) return json({ error: "invalid_report" }, 400);
      const { error } = await db.from("content_reports").insert({
        reporter_id: auth.uid,
        reported_user_id: target || null,
        content_type: contentType,
        content_id: contentId,
        reason,
      });
      if (error) throw error;
      return json({ ok: true }, 201);
    }
    if (!target || target === auth.uid) return json({ error: "invalid_target" }, 400);
    const { data: blocked } = await db.from("user_blocks").select("blocker_id").or(`and(blocker_id.eq.${auth.uid},blocked_id.eq.${target}),and(blocker_id.eq.${target},blocked_id.eq.${auth.uid})`).maybeSingle();

    if (action === "mark_read") {
      const { error } = await db.from("friend_messages").update({ read_at: now })
        .eq("sender_id", target).eq("recipient_id", auth.uid).is("read_at", null);
      if (error) throw error;
      return json({ ok: true });
    }

    if (action === "request") {
      if (blocked) return json({ error: "blocked" }, 403);
      const { data: already } = await db.from("user_friendships").select("friend_id").eq("user_id", auth.uid).eq("friend_id", target).maybeSingle();
      if (already) return json({ error: "already_friends" }, 409);
      const { data: request, error } = await db.from("friend_requests").insert({ sender_id: auth.uid, receiver_id: target }).select("id").single();
      if (error) return json({ error: error.code === "23505" ? "request_exists" : error.message }, error.code === "23505" ? 409 : 400);
      await notify(db, target, "friend_request", "Nova solicitação de amizade", `${auth.name} quer adicionar você.`, { sender_id: auth.uid, request_id: request.id }, `friend-request:${request.id}`);
      return json({ ok: true }, 201);
    }
    if (["accept", "decline"].includes(action)) {
      const requestId = String(body.request_id || "");
      const { data: request } = await db.from("friend_requests").select("*").eq("id", requestId).eq("receiver_id", auth.uid).eq("sender_id", target).eq("status", "pending").maybeSingle();
      if (!request) return json({ error: "request_not_found" }, 404);
      await db.from("friend_requests").update({ status: action === "accept" ? "accepted" : "declined", responded_at: now }).eq("id", requestId);
      if (action === "accept") {
        const { error } = await db.from("user_friendships").upsert([
          { user_id: auth.uid, friend_id: target, accepted_at: now, created_at: now },
          { user_id: target, friend_id: auth.uid, accepted_at: now, created_at: now },
        ]);
        if (error) throw error;
        const { data: anonymousMessages, error: anonymousError } = await db.from("anonymous_direct_messages")
          .select("id,sender_id,recipient_id,body,created_at")
          .or(`and(sender_id.eq.${auth.uid},recipient_id.eq.${target}),and(sender_id.eq.${target},recipient_id.eq.${auth.uid})`);
        if (anonymousError) throw anonymousError;
        if ((anonymousMessages || []).length) {
          const { error: migrationError } = await db.from("friend_messages").upsert(
            anonymousMessages!.map((message: any) => ({
              sender_id: message.sender_id,
              recipient_id: message.recipient_id,
              body: message.body,
              created_at: message.created_at,
              source_anonymous_id: message.id,
            })),
            { onConflict: "source_anonymous_id", ignoreDuplicates: true },
          );
          if (migrationError) throw migrationError;
          await db.from("anonymous_direct_messages").delete().in("id", anonymousMessages!.map((message: any) => message.id));
        }
        await notify(db, target, "friend_accepted", "Solicitação aceita", `${auth.name} aceitou sua amizade.`, { sender_id: auth.uid }, `friend-accepted:${requestId}`);
      }
      return json({ ok: true });
    }
    if (action === "cancel") {
      const requestId = String(body.request_id || "");
      const { error } = await db.from("friend_requests").update({ status: "cancelled", responded_at: now }).eq("id", requestId).eq("sender_id", auth.uid).eq("receiver_id", target).eq("status", "pending");
      if (error) throw error;
      return json({ ok: true });
    }
    if (action === "remove") {
      await db.from("user_friendships").delete().or(`and(user_id.eq.${auth.uid},friend_id.eq.${target}),and(user_id.eq.${target},friend_id.eq.${auth.uid})`);
      return json({ ok: true });
    }
    if (action === "block") {
      await db.from("user_blocks").upsert({ blocker_id: auth.uid, blocked_id: target });
      await db.from("user_friendships").delete().or(`and(user_id.eq.${auth.uid},friend_id.eq.${target}),and(user_id.eq.${target},friend_id.eq.${auth.uid})`);
      await db.from("friend_requests").update({ status: "cancelled", responded_at: now }).eq("status", "pending").or(`and(sender_id.eq.${auth.uid},receiver_id.eq.${target}),and(sender_id.eq.${target},receiver_id.eq.${auth.uid})`);
      return json({ ok: true });
    }
    if (action === "unblock") {
      await db.from("user_blocks").delete().eq("blocker_id", auth.uid).eq("blocked_id", target);
      return json({ ok: true });
    }
    if (action === "send_message") {
      if (blocked) return json({ error: "blocked" }, 403);
      const text = String(body.message || "").trim().slice(0, 1000);
      if (!text) return json({ error: "empty_message" }, 400);
      const { data: friend } = await db.from("user_friendships").select("friend_id").eq("user_id", auth.uid).eq("friend_id", target).maybeSingle();
      if (!friend) return json({ error: "not_friends" }, 403);
      const { data, error } = await db.from("friend_messages").insert({ sender_id: auth.uid, recipient_id: target, body: text }).select().single();
      if (error) throw error;
      await notify(db, target, "message", auth.name, text.slice(0, 180), { sender_id: auth.uid, message_id: data.id }, `message:${data.id}`);
      return json({ message: data }, 201);
    }
    return json({ error: "unknown_action" }, 400);
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    return json({ error: message }, message.includes("token") || message === "invalid_user" ? 401 : 500);
  }
});
