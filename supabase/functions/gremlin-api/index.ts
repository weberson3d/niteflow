import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient, type SupabaseClient } from "jsr:@supabase/supabase-js@2";
import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";
import { canonicalCategory, canonicalPlaceCategory, categoryFilterMatches, diversifyRecommendations, inferCategoryAffinities, normalizeRecommendationText, placeCategoryMetadata, type BehaviorSignal, type CategoryGroup, type CategoryKey } from "../_shared/recommendation.ts";

const FIREBASE_PROJECT_ID = Deno.env.get("FIREBASE_PROJECT_ID") || "auria-7720c";
const FIREBASE_JWKS = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"),
  { timeoutDuration: 5000 },
);
const MAX_CANDIDATES = 120;
const MAX_PLACE_MEDIA = 20;
const MAX_POST_MEDIA = 400;
const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status,
  headers: { ...cors, "Content-Type": "application/json" },
});

type Db = SupabaseClient;
type FirebaseIdentity = {
  uid: string;
  name: string;
  email: string;
  picture: string | null;
  guest: boolean;
};
type PlaceRow = Record<string, unknown> & { place_id: string; name: string };
type Pulse = {
  level: number | null;
  label: string;
  signal_type: string;
  source: string | null;
  confidence: string;
  updated_at: string | null;
  evidence_count: number;
  live_percent: number | null;
  estimated_percent: number | null;
};
type RecommendationRow = PlaceRow & {
  category: string;
  category_key: CategoryKey;
  category_group: CategoryGroup;
  category_label: string;
  price_tier: number | null;
  distance_km: number | null;
  estimated_travel_minutes: number | null;
  event_today: boolean;
  category_filter_match: boolean;
  details: Record<string, unknown>;
  pulse: Pulse;
  favorite: boolean;
  score: number;
  reasons: string[];
};
type SocialAccess = {
  blockedIds: Set<string>;
  friendIds: Set<string>;
  canView: (ownerId: string, visibility?: unknown) => boolean;
};

function cleanText(value: unknown, max: number) {
  return String(value ?? "").trim().slice(0, max);
}

function errorMessage(error: unknown): string {
  if (error instanceof Error) return error.message;
  if (error && typeof error === "object") {
    const value = error as Record<string, unknown>;
    return [value.message, value.code]
      .map((item) => String(item || "").trim()).filter(Boolean).join(" | ").slice(0, 500) || "unknown_error";
  }
  return String(error || "unknown_error").slice(0, 500);
}

function stringArray(value: unknown, maxItems = 20, maxLength = 60): string[] {
  if (!Array.isArray(value)) return [];
  return [...new Set(value.map((item) => cleanText(item, maxLength)).filter(Boolean))].slice(0, maxItems);
}

async function requireEligiblePlace(db: Db, placeId: string) {
  const { data: eligible, error } = await db.rpc("gremlin_place_is_eligible", { requested_place_id: placeId });
  if (error) throw error;
  if (!eligible) throw new ApiError("place_not_available", 404);
}

async function eligiblePlaceSet(db: Db, placeIds: unknown[]) {
  const ids = [...new Set(placeIds.map((value) => cleanText(value, 200)).filter(Boolean))].slice(0, 2000);
  if (!ids.length) return new Set<string>();
  const { data, error } = await db.from("gremlin_place_catalog").select("place_id")
    .in("place_id", ids).eq("state", "approved");
  if (error) throw error;
  return new Set((data || []).map((row) => row.place_id));
}

async function socialAccess(db: Db, viewerId: string): Promise<SocialAccess> {
  const [{ data: blocks, error: blockError }, { data: friendships, error: friendError }] = await Promise.all([
    db.from("user_blocks").select("blocker_id,blocked_id")
      .or(`blocker_id.eq.${viewerId},blocked_id.eq.${viewerId}`).limit(2000),
    db.from("user_friendships").select("user_id,friend_id")
      .or(`user_id.eq.${viewerId},friend_id.eq.${viewerId}`).limit(2000),
  ]);
  if (blockError) throw blockError;
  if (friendError) throw friendError;
  const blockedIds = new Set<string>();
  for (const row of blocks || []) blockedIds.add(row.blocker_id === viewerId ? row.blocked_id : row.blocker_id);
  const friendIds = new Set<string>();
  for (const row of friendships || []) friendIds.add(row.user_id === viewerId ? row.friend_id : row.user_id);
  return {
    blockedIds,
    friendIds,
    canView: (ownerId, visibility = "public") => ownerId === viewerId || (!blockedIds.has(ownerId) && (
      visibility === "public" || visibility === "friends" && friendIds.has(ownerId)
    )),
  };
}

async function requireVisiblePost(db: Db, viewerId: string, postId: string) {
  const { data: post, error } = await db.from("gremlin_posts")
    .select("id,user_id,place_id,visibility").eq("id", postId).eq("status", "published").maybeSingle();
  if (error) throw error;
  if (!post) throw new ApiError("post_not_found", 404);
  const access = await socialAccess(db, viewerId);
  if (!access.canView(post.user_id, post.visibility)) throw new ApiError("post_not_found", 404);
  if (post.place_id) await requireEligiblePlace(db, post.place_id);
  return post;
}

async function enforceRateLimit(db: Db, userId: string, action: string, limit: number, windowSeconds: number) {
  if (!await consumeRateLimit(db, userId, action, limit, windowSeconds)) throw new ApiError("rate_limited", 429);
}

async function consumeRateLimit(db: Db, userId: string, action: string, limit: number, windowSeconds: number) {
  const { data: result, error } = await db.rpc("gremlin_consume_api_rate_limit", {
    p_user_id: userId,
    p_api_name: action,
    p_limit: limit,
    p_window_seconds: windowSeconds,
    p_cost: 1,
  });
  if (error) throw new Error(`rate_limit_${action}: ${errorMessage(error)}`);
  return result?.allowed === true;
}

async function registerCityDemand(db: Db, userId: string, latitude: number, longitude: number) {
  const { data: result, error } = await db.rpc("gremlin_register_city_demand_for_user", {
    p_user_id: userId,
    p_lat: latitude,
    p_lng: longitude,
    p_city_hint: null,
    p_event_id: crypto.randomUUID(),
  });
  if (error) throw error;
  return result as { allowed?: boolean; area_key?: string; reason?: string } | null;
}

async function hasVerifiedPresence(db: Db, userId: string, placeId: string) {
  const { data, error } = await db.from("verified_place_presence").select("user_id")
    .eq("user_id", userId).eq("place_id", placeId).gt("expires_at", new Date().toISOString()).maybeSingle();
  if (error) throw error;
  return Boolean(data);
}

async function resolveVerifiedVisit(db: Db, userId: string, placeId: string, requestedVisitId: string | null) {
  if (!await hasVerifiedPresence(db, userId, placeId)) return null;
  if (requestedVisitId) {
    const { data, error } = await db.from("gremlin_visits").select("id").eq("id", requestedVisitId)
      .eq("user_id", userId).eq("place_id", placeId).eq("confirmation_method", "location").maybeSingle();
    if (error) throw error;
    if (data) return data.id;
  }
  const { data: visit, error } = await db.from("gremlin_visits").insert({
    user_id: userId,
    place_id: placeId,
    confirmation_method: "location",
    visibility: "private",
  }).select("id").single();
  if (error) throw error;
  return visit.id;
}

function slug(value: string) {
  return value.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase()
    .replace(/[^a-z0-9._]/g, "").replace(/^[._]+|[._]+$/g, "").slice(0, 18) || "gremlin";
}

async function firebaseUser(req: Request): Promise<FirebaseIdentity> {
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) throw new ApiError("missing_token", 401);
  try {
    const { payload } = await jwtVerify(token, FIREBASE_JWKS, {
      issuer: `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`,
      audience: FIREBASE_PROJECT_ID,
    });
    if (!payload.sub) throw new Error("missing_sub");
    const firebase = payload.firebase as Record<string, unknown> | undefined;
    return {
      uid: payload.sub,
      name: cleanText(payload.name || payload.email?.toString().split("@")[0] || "Visitante", 80),
      email: cleanText(payload.email, 320),
      picture: payload.picture ? cleanText(payload.picture, 1200) : null,
      guest: firebase?.sign_in_provider === "anonymous",
    };
  } catch {
    throw new ApiError("invalid_token", 401);
  }
}

class ApiError extends Error {
  constructor(message: string, readonly status = 400) {
    super(message);
  }
}

async function ensureProfile(db: Db, auth: FirebaseIdentity) {
  const { data: existing, error: readError } = await db.from("social_profiles")
    .select("*").eq("user_id", auth.uid).maybeSingle();
  if (readError) throw readError;
  if (existing) return existing;
  const base = slug(auth.email.split("@")[0] || auth.name);
  const profile = {
    user_id: auth.uid,
    username: `${base.slice(0, 12)}.${auth.uid.slice(0, 5).toLowerCase()}`,
    display_name: auth.name || "Visitante",
    avatar_url: auth.picture,
    searchable: !auth.guest,
    profile_visibility: auth.guest ? "private" : "public",
    activity_visibility: auth.guest ? "private" : "friends",
    stats_visibility: auth.guest ? "private" : "friends",
  };
  const { error } = await db.from("social_profiles").upsert(profile, {
    onConflict: "user_id",
    ignoreDuplicates: true,
  });
  if (error) throw error;
  const { data, error: rereadError } = await db.from("social_profiles")
    .select("*").eq("user_id", auth.uid).single();
  if (rereadError) throw rereadError;
  return data;
}

async function fallbackCatalogPlaces(db: Db, userId: string, query: string): Promise<PlaceRow[]> {
  const { data: profile, error: profileError } = await db.from("social_profiles")
    .select("city").eq("user_id", userId).maybeSingle();
  if (profileError) throw profileError;
  const city = cleanText(profile?.city, 100);
  const safeQuery = query.replace(/[,%()]/g, " ").trim();
  let catalogQuery = db.from("gremlin_place_catalog")
    .select("place_id,city_name,category_name,quality_score").eq("state", "approved")
    .order("quality_score", { ascending: false }).limit(MAX_CANDIDATES);
  if (safeQuery) catalogQuery = catalogQuery.or(`city_name.ilike.%${safeQuery}%,category_name.ilike.%${safeQuery}%`);
  else if (city) catalogQuery = catalogQuery.ilike("city_name", `%${city}%`);
  const { data: catalog, error: catalogError } = await catalogQuery;
  if (catalogError) throw catalogError;

  let placeIds = (catalog || []).map((row) => row.place_id);
  if (safeQuery) {
    const { data: namedPlaces, error: nameError } = await db.from("places").select("place_id")
      .ilike("name", `%${safeQuery}%`).limit(MAX_CANDIDATES);
    if (nameError) throw nameError;
    const eligibleNamed = await eligiblePlaceSet(db, (namedPlaces || []).map((row) => row.place_id));
    placeIds = [...new Set([...placeIds, ...eligibleNamed])].slice(0, MAX_CANDIDATES);
  }
  if (!placeIds.length) return [];
  const { data: places, error: placeError } = await db.from("places")
    .select("place_id,name,business_status,latitude,longitude,rating,user_ratings_total,vicinity,formatted_address,short_formatted_address,primary_type,primary_type_display_name,types,google_maps_uri,website_uri,national_phone_number,price_level,regular_opening_hours,cover_photo_url,open_now")
    .in("place_id", placeIds.slice(0, MAX_CANDIDATES)).limit(MAX_CANDIDATES);
  if (placeError) throw placeError;
  const { data: media, error: mediaError } = await db.from("gremlin_place_media_assets")
    .select("id,place_id,public_url,is_primary,validated_at").in("place_id", placeIds.slice(0, MAX_CANDIDATES))
    .eq("validation_state", "valid").not("public_url", "is", null)
    .order("is_primary", { ascending: false }).order("validated_at", { ascending: false }).limit(MAX_CANDIDATES * 3);
  if (mediaError) throw mediaError;
  const mediaByPlace = new Map<string, Record<string, unknown>>();
  for (const item of media || []) if (!mediaByPlace.has(item.place_id)) mediaByPlace.set(item.place_id, item);
  const order = new Map(placeIds.map((id, index) => [id, index]));
  return (places || []).map((place) => ({
    ...place,
    cover_photo_url: mediaByPlace.get(place.place_id)?.public_url || place.cover_photo_url,
    media_asset_id: mediaByPlace.get(place.place_id)?.id || null,
    distance_km: null,
  } as PlaceRow)).sort((a, b) => (order.get(a.place_id) || 0) - (order.get(b.place_id) || 0));
}

function priceTier(value: unknown): number | null {
  const raw = String(value ?? "").toUpperCase();
  const names: Record<string, number> = {
    PRICE_LEVEL_FREE: 1,
    PRICE_LEVEL_INEXPENSIVE: 1,
    PRICE_LEVEL_MODERATE: 2,
    PRICE_LEVEL_EXPENSIVE: 3,
    PRICE_LEVEL_VERY_EXPENSIVE: 4,
  };
  if (names[raw]) return names[raw];
  const parsed = Number(value);
  return Number.isFinite(parsed) && parsed >= 1 && parsed <= 4 ? parsed : null;
}

function intentBoost(intent: string, category: string, detail: Record<string, unknown>, pulseLevel: number | null, signalType: string) {
  const tags = Array.isArray(detail.tags) ? detail.tags.map((item) => String(item)) : [];
  const haystack = `${category} ${tags.join(" ")}`.toLowerCase();
  const match = (...terms: string[]) => terms.some((term) => haystack.includes(term));
  switch (intent) {
    case "Comer bem": return match("restaurant", "restaurante", "food", "comida", "cafe") ? [20, "Combina com sua vontade de comer bem."] as const : [0, ""] as const;
    case "Beber e conversar": return match("bar", "pub", "beer", "vinho") ? [20, "Bom para beber e conversar."] as const : [0, ""] as const;
    case "Lugar movimentado": return pulseLevel != null && pulseLevel >= 3
      ? [22, signalType === "live" ? "Está movimentado agora." : "Costuma ficar movimentado neste horário."] as const
      : [0, ""] as const;
    case "Lugar tranquilo": return pulseLevel != null && pulseLevel <= 2 ? [22, "O Pulso indica um ambiente tranquilo."] as const : [0, ""] as const;
    case "Música ao vivo": return detail.live_music === true || match("live music", "música ao vivo") ? [24, "Tem música ao vivo."] as const : [0, ""] as const;
    case "Encontro a dois": return detail.good_for_date === true ? [22, "Combina com um encontro a dois."] as const : [0, ""] as const;
    case "Passeio em família": return detail.good_for_family === true || match("park", "parque", "museum", "museu") ? [20, "Boa opção para a família."] as const : [0, ""] as const;
    case "Conhecer a cidade": return match("tourist", "museum", "park", "landmark", "ponto turístico") ? [22, "Uma boa descoberta na cidade."] as const : [0, ""] as const;
    case "Sair com amigos": return match("bar", "club", "restaurant", "bowling") ? [16, "Funciona bem para sair com amigos."] as const : [0, ""] as const;
    case "Surpreenda-me": return [8, "Uma descoberta fora do óbvio."] as const;
    default: return [0, ""] as const;
  }
}

async function recommendationPayload(db: Db, userId: string, url: URL): Promise<RecommendationRow[]> {
  const latitudeValue = url.searchParams.get("lat"), longitudeValue = url.searchParams.get("lng");
  const latitude = Number(latitudeValue), longitude = Number(longitudeValue);
  const hasLocation = latitudeValue !== null && longitudeValue !== null && Number.isFinite(latitude) &&
    latitude >= -85 && latitude <= 85 && Number.isFinite(longitude) && longitude >= -180 && longitude <= 180;
  const intent = cleanText(url.searchParams.get("intent"), 80);
  const excluded = new Set((url.searchParams.get("exclude") || "").split(",").filter(Boolean).slice(0, 30));
  const action = url.searchParams.get("action") || "recommendations";
  let filters: Record<string, unknown> = {};
  try { filters = JSON.parse(url.searchParams.get("filters") || "{}"); } catch { /* ignored */ }

  if (hasLocation) {
    await registerCityDemand(db, userId, latitude, longitude);
  }

  const [
    access,
    { data: preferences, error: preferencesError },
    { data: signals, error: signalsError },
    { data: preferenceSignals, error: preferenceSignalsError },
    { data: favorites, error: favoritesError },
    { data: visits, error: visitsError },
    { data: ownReviews, error: ownReviewsError },
    { data: ownPosts, error: ownPostsError },
    { data: weightConfig, error: weightsError },
  ] = await Promise.all([
    socialAccess(db, userId),
    db.from("gremlin_preferences").select("*").eq("user_id", userId).maybeSingle(),
    db.from("gremlin_recommendation_signals").select("place_id,signal_type,reason,dwell_ms,created_at")
      .eq("user_id", userId).gte("created_at", new Date(Date.now() - 45 * 86400000).toISOString())
      .not("place_id", "is", null).order("created_at", { ascending: false }).limit(400),
    db.from("gremlin_recommendation_signals").select("place_id,signal_type,reason,dwell_ms,created_at")
      .eq("user_id", userId).in("signal_type", ["search", "filter"])
      .gte("created_at", new Date(Date.now() - 45 * 86400000).toISOString()).order("created_at", { ascending: false }).limit(100),
    db.from("gremlin_favorites").select("place_id").eq("user_id", userId).limit(1000),
    db.from("gremlin_visits").select("place_id,visited_at").eq("user_id", userId)
      .gte("visited_at", new Date(Date.now() - 45 * 86400000).toISOString()).order("visited_at", { ascending: false }).limit(200),
    db.from("gremlin_reviews").select("place_id,created_at").eq("user_id", userId).eq("status", "published")
      .gte("created_at", new Date(Date.now() - 45 * 86400000).toISOString()).order("created_at", { ascending: false }).limit(200),
    db.from("gremlin_posts").select("place_id,created_at").eq("user_id", userId).eq("status", "published")
      .gte("created_at", new Date(Date.now() - 45 * 86400000).toISOString()).order("created_at", { ascending: false }).limit(200),
    db.from("gremlin_recommendation_weights").select("*").eq("profile_key", "default").single(),
  ]);
  if (preferencesError) throw preferencesError;
  if (signalsError) throw signalsError;
  if (preferenceSignalsError) throw preferenceSignalsError;
  if (favoritesError) throw favoritesError;
  if (visitsError) throw visitsError;
  if (ownReviewsError) throw ownReviewsError;
  if (ownPostsError) throw ownPostsError;
  if (weightsError) throw weightsError;
  const favoriteIds = new Set((favorites || []).map((row) => row.place_id));
  const authoritativeSignalTypes = new Set(["favorite", "unfavorite", "visit_confirmed", "reviewed", "posted"]);
  const behaviorSignals: BehaviorSignal[] = [
    ...((signals || []) as BehaviorSignal[]).filter((signal) => !authoritativeSignalTypes.has(String(signal.signal_type))),
    ...((preferenceSignals || []) as BehaviorSignal[]),
    ...(visits || []).map((row) => ({ place_id: row.place_id, signal_type: "visit_confirmed", created_at: row.visited_at })),
    ...(ownReviews || []).map((row) => ({ place_id: row.place_id, signal_type: "reviewed", created_at: row.created_at })),
    ...(ownPosts || []).map((row) => ({ place_id: row.place_id, signal_type: "posted", created_at: row.created_at })),
  ];
  const weights = {
    taste: Number(weightConfig.taste),
    movement: Number(weightConfig.movement),
    quality: Number(weightConfig.quality),
    distance: Number(weightConfig.distance),
    timeFit: Number(weightConfig.time_fit),
    discovery: Number(weightConfig.discovery),
  };
  const weightTotal = Object.values(weights).reduce((total, value) => total + value, 0) || 1;

  const preferenceDistance = Math.max(0.5, Math.min(250, Number(preferences?.max_distance_km || 15)));
  const filterDistance = Number(filters.max_distance_km);
  const maxDistance = action === "search" && Number.isFinite(filterDistance) && filterDistance > 0
    ? Math.max(0.5, Math.min(250, filterDistance))
    : preferenceDistance;
  const catalogQuery = action === "search" ? cleanText(url.searchParams.get("q"), 100) : "";
  const normalizedCatalogQuery = normalizeRecommendationText(catalogQuery);
  const queryCategory = canonicalCategory(catalogQuery);
  const queryGroup = ({
    gastronomia: "gastronomy",
    comida: "gastronomy",
    "bares e vida noturna": "nightlife_group",
    "vida noturna": "nightlife_group",
    lazer: "leisure_culture",
    cultura: "leisure_culture",
    "lazer e cultura": "leisure_culture",
  } as Record<string, CategoryGroup>)[normalizedCatalogQuery];
  const queryCategoryFilter = queryCategory !== "other" ? queryCategory : queryGroup;
  const requestedCategoryFilters = [filters.category, ...stringArray(filters.categories), queryCategoryFilter].filter(Boolean);
  const candidateLimit = action === "search" && requestedCategoryFilters.length ? 300 : MAX_CANDIDATES;
  let places: PlaceRow[] = [];
  if (hasLocation) {
    const { data: catalogRows, error: placesError } = await db.rpc("gremlin_catalog_candidates", {
      p_lat: latitude,
      p_lng: longitude,
      p_radius_km: maxDistance,
      p_query: queryCategoryFilter ? "" : catalogQuery,
    });
    if (placesError) throw placesError;
    places = ((catalogRows || []) as Record<string, unknown>[]).slice(0, candidateLimit).map((row) => ({
      ...(row.place as PlaceRow),
      distance_km: Number(row.distance_km),
    }));
  }
  if (!places.length && !hasLocation) places = await fallbackCatalogPlaces(db, userId, catalogQuery);
  const ids = places.map((place) => place.place_id).slice(0, candidateLimit);
  const behaviorIds = [...new Set([...behaviorSignals.map((row) => row.place_id), ...favoriteIds].filter(Boolean))].slice(0, 500);
  const nextDay = new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString();
  const [
    { data: details },
    { data: pulseRows, error: pulseError },
    { data: catalogQuality, error: qualityError },
    { data: eventRows, error: eventsError },
    { data: behaviorPlaces, error: behaviorPlacesError },
  ] = await Promise.all([
    ids.length ? db.from("gremlin_place_details").select("*").in("place_id", ids).limit(candidateLimit) : Promise.resolve({ data: [] }),
    ids.length ? db.rpc("gremlin_pulse_snapshots", { p_place_ids: ids }) : Promise.resolve({ data: [], error: null }),
    ids.length ? db.from("gremlin_place_catalog").select("place_id,quality_score,weighted_rating,category_percentile")
      .in("place_id", ids).eq("state", "approved").limit(candidateLimit) : Promise.resolve({ data: [], error: null }),
    ids.length && filters.events_today === true
      ? db.from("user_events").select("place_id,creator_id,visibility").in("place_id", ids).gte("expires_at", new Date().toISOString())
        .or(`starts_at.is.null,starts_at.lte.${nextDay}`).limit(100)
      : Promise.resolve({ data: [], error: null }),
    behaviorIds.length ? db.from("places").select("place_id,primary_type,primary_type_display_name,types").in("place_id", behaviorIds).limit(500) : Promise.resolve({ data: [], error: null }),
  ]);
  if (pulseError) throw pulseError;
  if (qualityError) throw qualityError;
  if (eventsError) throw eventsError;
  if (behaviorPlacesError) throw behaviorPlacesError;
  const detailByPlace = new Map((details || []).map((row) => [row.place_id, row]));
  const qualityByPlace = new Map((catalogQuality || []).map((row) => [row.place_id, row]));
  const eventPlaceIds = new Set((eventRows || []).filter((row) =>
    access.canView(row.creator_id, row.visibility === "private" ? "private" : "public")
  ).map((row) => row.place_id).filter(Boolean));
  const pulseByPlace = new Map<string, Pulse>(((pulseRows || []) as Record<string, unknown>[]).map((row) => [String(row.place_id), {
    level: row.movement_level,
    label: row.movement_label || "",
    signal_type: row.signal_type || "insufficient",
    source: row.source_label || null,
    confidence: row.confidence || "baixa",
    updated_at: row.updated_at || null,
    evidence_count: Number(row.evidence_count || 0),
    live_percent: row.live_percent,
    estimated_percent: row.estimated_percent,
  } as Pulse]));
  const signalsByPlace = new Map<string, Record<string, number>>();
  for (const signal of signals || []) {
    if (!signal.place_id) continue;
    const counts = signalsByPlace.get(signal.place_id) || {};
    counts[signal.signal_type] = (counts[signal.signal_type] || 0) + 1;
    signalsByPlace.set(signal.place_id, counts);
  }
  const behaviorCategoryByPlace = new Map((behaviorPlaces || []).map((row) => [
    row.place_id,
    canonicalPlaceCategory(row.primary_type, row.primary_type_display_name, row.types),
  ]));
  const categoryAffinities = inferCategoryAffinities(behaviorSignals, behaviorCategoryByPlace, favoriteIds);
  const excludedCategories = new Set<string>(stringArray(preferences?.excluded_categories).map((item) => canonicalCategory(item)).filter((item) => item !== "other"));
  const tasteTerms = [
    ...stringArray(preferences?.favorite_cuisines),
    ...stringArray(preferences?.favorite_music),
  ].map(normalizeRecommendationText).filter(Boolean);
  const priceMin = Number(preferences?.price_min || 1);
  const priceMax = Number(preferences?.price_max || 4);
  const atmosphere = String(preferences?.atmosphere || "balanced");
  const companions = new Set(stringArray(preferences?.usual_companions).map(normalizeRecommendationText));
  const accessibilityRequired = preferences?.accessibility_required === true;

  const ranked = (places || []).map((place: PlaceRow) => {
    const detail = (detailByPlace.get(place.place_id) || {}) as Record<string, unknown>;
    const pulse = pulseByPlace.get(place.place_id) || {
      level: null,
      label: "",
      signal_type: "insufficient",
      source: null,
      confidence: "baixa",
      updated_at: null,
      evidence_count: 0,
      live_percent: null,
      estimated_percent: null,
    };
    const distanceKm = place.distance_km == null ? Number.NaN : Number(place.distance_km);
    const category = cleanText(place.primary_type_display_name || place.primary_type, 80);
    const placeTypes = Array.isArray(place.types) ? place.types.map((item) => String(item)) : [];
    const detailTags = Array.isArray(detail.tags) ? detail.tags.map((item: unknown) => String(item)) : [];
    const normalizedCategory = normalizeRecommendationText(`${category} ${placeTypes.join(" ")} ${detailTags.join(" ")}`);
    const categoryMetadata = placeCategoryMetadata(place.primary_type, category, placeTypes, detailTags);
    const categoryKey = categoryMetadata.category_key;
    const categoryFilters = requestedCategoryFilters;
    const estimatedTravelMinutes = Number.isFinite(distanceKm) ? Math.max(5, Math.ceil(distanceKm / 25 * 60 + 5)) : null;
    const tier = Number(detail.price_tier || priceTier(place.price_level));
    const history = signalsByPlace.get(place.place_id) || {};
    const reasons: { value: string; weight: number }[] = [];
    const excludedByPreference = excludedCategories.has(categoryKey);
    const contentTaste = tasteTerms.length ? (tasteTerms.some((term) => normalizedCategory.includes(term)) ? .8 : .45) : .5;
    const behaviorAffinity = categoryAffinities.get(categoryKey) || 0;
    const behaviorTaste = Math.max(.15, Math.min(.85, .5 + behaviorAffinity * .35));
    const permanentTaste = categoryAffinities.has(categoryKey) ? contentTaste * .35 + behaviorTaste * .65 : contentTaste;
    const [intentPoints, intentReason] = intentBoost(intent, normalizedCategory, detail, pulse.level, pulse.signal_type);
    const intentTaste = intent ? Math.min(1, intentPoints / 24) : permanentTaste;
    const tasteScore = Math.min(1, Math.max(0,
      permanentTaste * (intent ? .6 : 1) + intentTaste * (intent ? .4 : 0) +
      (favoriteIds.has(place.place_id) ? .15 : 0)
    ));
    const explicitMovementIntent = intent === "Lugar tranquilo" || intent === "Lugar movimentado";
    const prefersQuiet = intent === "Lugar tranquilo" || (!explicitMovementIntent && atmosphere === "quiet");
    const prefersBusy = intent === "Lugar movimentado" || (!explicitMovementIntent && atmosphere === "busy");
    const rawMovement = pulse.level == null ? .4 : prefersQuiet
      ? 1 - (pulse.level - 1) / 3
      : prefersBusy ? pulse.level / 4 : Math.max(.35, 1 - Math.abs(pulse.level - 2.5) / 2.5);
    const movementReliability = pulse.signal_type === "live" ? 1 : pulse.confidence === "alta" ? .9 : pulse.confidence === "média" ? .8 : .6;
    const movementScore = Math.max(0, Math.min(1, rawMovement * movementReliability + .35 * (1 - movementReliability)));
    const catalogScore = qualityByPlace.get(place.place_id);
    const qualityScore = Math.max(0, Math.min(1, Number(catalogScore?.quality_score || 0) / 100));
    const distanceScore = Number.isFinite(distanceKm) ? Math.max(0, 1 - distanceKm / maxDistance) : 0;
    const timeScore = place.open_now === true ? 1 : place.open_now === false ? 0 : .4;
    const exposureCount = Number(history.impression || 0) + Number(history.view || 0);
    const discoveryScore = Math.max(.05, 1 / (1 + exposureCount * .55 + Number(history.accepted || 0)));
    const components = {
      taste: tasteScore,
      movement: movementScore,
      quality: qualityScore,
      distance: distanceScore,
      time_fit: timeScore,
      discovery: discoveryScore,
    };
    let score = (
      components.taste * weights.taste +
      components.movement * weights.movement +
      components.quality * weights.quality +
      components.distance * weights.distance +
      components.time_fit * weights.timeFit +
      components.discovery * weights.discovery
    ) / weightTotal * 100;
    score -= Math.min(45, Number(history.dismissed || 0) * 10 + Number(history.disliked || 0) * 24);
    if (tier && (tier < priceMin || tier > priceMax)) score -= 25;
    if (accessibilityRequired) score += detail.accessible === true ? 5 : detail.accessible === false ? -20 : 0;
    const companionFit = (companions.has("familia") && detail.good_for_family === true) ||
      (companions.has("parceiro") && detail.good_for_date === true) ||
      (companions.has("amigos") && ["bars", "nightlife", "restaurants"].includes(categoryKey)) ||
      (companions.has("sozinho") && ["cafes", "parks", "culture", "attractions"].includes(categoryKey));
    if (companionFit) score += 4;
    if (excludedByPreference || excluded.has(place.place_id)) score = -1000;

    if (behaviorAffinity >= .15) reasons.push({ value: "Baseado nos lugares que você costuma escolher.", weight: components.taste * weights.taste + 1 });
    else if (tasteScore >= .65) reasons.push({ value: "Combina com seus gostos.", weight: components.taste * weights.taste });
    if (intentReason) reasons.push({ value: intentReason, weight: intentTaste * weights.taste });
    if (pulse.level != null && pulse.label) reasons.push({
      value: pulse.signal_type === "live" ? pulse.label : pulse.signal_type === "estimated" ? "Movimento estimado para este horário." : pulse.label,
      weight: components.movement * weights.movement,
    });
    if (qualityScore >= .7) reasons.push({ value: "Tem qualidade acima da média na cidade.", weight: components.quality * weights.quality });
    if (distanceKm <= Math.min(5, maxDistance)) reasons.push({ value: "Fica perto de você.", weight: components.distance * weights.distance });
    if (place.open_now === true) reasons.push({ value: "Está aberto agora.", weight: components.time_fit * weights.timeFit });
    if (discoveryScore >= .8) reasons.push({ value: "É uma descoberta nova para você.", weight: components.discovery * weights.discovery });
    if (tier && tier >= priceMin && tier <= priceMax) reasons.push({ value: "Está dentro da sua faixa de preço.", weight: 2 });
    if (accessibilityRequired && detail.accessible === true) reasons.push({ value: "Atende à sua prioridade de acessibilidade.", weight: 5 });
    if (companionFit) reasons.push({ value: "Combina com quem costuma sair com você.", weight: 4 });
    return {
      ...place,
      category,
      ...categoryMetadata,
      learned_category: categoryKey,
      price_tier: tier || null,
      distance_km: Number.isFinite(distanceKm) ? Math.round(distanceKm * 10) / 10 : null,
      estimated_travel_minutes: estimatedTravelMinutes,
      event_today: eventPlaceIds.has(place.place_id),
      category_filter_match: categoryFilterMatches(categoryFilters, categoryKey, normalizedCategory),
      details: detail,
      pulse,
      favorite: favoriteIds.has(place.place_id),
      score: Math.round(score * 10) / 10,
      score_components: Object.fromEntries(Object.entries(components).map(([key, value]) => [key, Math.round(value * 1000) / 1000])),
      weight_profile: "default",
      reasons: reasons.sort((a, b) => b.weight - a.weight).slice(0, 3).map((item) => item.value),
    };
  }).filter((place) => place.score > -100).sort((a, b) => b.score - a.score);
  const diversified = diversifyRecommendations(ranked, (place) => String(place.learned_category), (place) => Number(place.score));
  return action === "search" && queryCategoryFilter ? diversified.filter((place) => place.category_filter_match === true) : diversified;
}

async function signedMedia(db: Db, rows: Record<string, unknown>[]): Promise<Record<string, unknown>[]> {
  return await Promise.all(rows.slice(0, MAX_POST_MEDIA).map(async (row) => {
    const path = String(row.storage_path);
    const { data } = await db.storage.from("gremlin-media").createSignedUrl(path, 3600);
    return { ...row, url: data?.signedUrl || null };
  }));
}

async function feedStep<T>(name: string, operation: () => PromiseLike<T>): Promise<T> {
  try {
    return await operation();
  } catch (error) {
    throw new Error(`feed_${name}: ${errorMessage(error)}`);
  }
}

async function feedPayload(db: Db, userId: string, url: URL) {
  const recommendations = await feedStep("recommendations", () => recommendationPayload(db, userId, url));
  const [access, { data: follows }, { data: posts, error }] = await feedStep("social", () => Promise.all([
    socialAccess(db, userId),
    db.from("gremlin_follows").select("followed_id").eq("follower_id", userId).limit(2000),
    db.from("gremlin_posts").select("*").eq("status", "published").order("created_at", { ascending: false }).limit(80),
  ]));
  if (error) throw error;
  const friendIds = access.friendIds;
  const followedIds = new Set((follows || []).map((row) => row.followed_id));
  let visible = (posts || []).filter((post) => access.canView(post.user_id, post.visibility));
  const referencedPlaceIds = [...new Set(visible.map((post) => post.place_id).filter(Boolean))];
  if (referencedPlaceIds.length) {
    const { data: eligibleCatalog, error: eligibleError } = await db.from("gremlin_place_catalog")
      .select("place_id").in("place_id", referencedPlaceIds).eq("state", "approved");
    if (eligibleError) throw eligibleError;
    const eligibleIds = new Set((eligibleCatalog || []).map((row) => row.place_id));
    visible = visible.filter((post) => !post.place_id || eligibleIds.has(post.place_id));
  }
  const postIds = visible.map((post) => post.id);
  const userIds = [...new Set(visible.map((post) => post.user_id))];
  const placeIds = [...new Set(visible.map((post) => post.place_id).filter(Boolean))];
  const [{ data: profiles }, { data: places }, { data: media }, { data: likes }, { data: comments }] = await Promise.all([
    userIds.length ? db.from("social_profiles").select("user_id,username,display_name,avatar_url").in("user_id", userIds) : Promise.resolve({ data: [] }),
    placeIds.length ? db.from("places").select("place_id,name,cover_photo_url").in("place_id", placeIds) : Promise.resolve({ data: [] }),
    postIds.length ? db.from("gremlin_post_media").select("*").in("post_id", postIds).order("sort_order").limit(MAX_POST_MEDIA) : Promise.resolve({ data: [] }),
    postIds.length ? db.from("gremlin_post_likes").select("post_id,user_id").in("post_id", postIds).limit(4000) : Promise.resolve({ data: [] }),
    postIds.length ? db.from("gremlin_post_comments").select("id,post_id,user_id,body,created_at").in("post_id", postIds).eq("status", "published").limit(2000) : Promise.resolve({ data: [] }),
  ]);
  const mediaWithUrls = await signedMedia(db, media || []);
  const visibleLikes = (likes || []).filter((item) => !access.blockedIds.has(item.user_id));
  const visibleComments = (comments || []).filter((item) => !access.blockedIds.has(item.user_id));
  const profileMap = new Map((profiles || []).map((row) => [row.user_id, row]));
  const placeMap = new Map((places || []).map((row) => [row.place_id, row]));
  const now = Date.now();
  const enrichedPosts = visible.map((post) => {
      const affinity = post.user_id === userId ? 50 : friendIds.has(post.user_id) ? 35 : followedIds.has(post.user_id) ? 25 : 0;
      const ageHours = Math.max(0, (now - Date.parse(post.created_at)) / 3600000);
      return {
        ...post,
        author: profileMap.get(post.user_id),
        place: post.place_id ? placeMap.get(post.place_id) : null,
        media: mediaWithUrls.filter((item) => item.post_id === post.id),
        like_count: visibleLikes.filter((item) => item.post_id === post.id).length,
        liked_by_me: visibleLikes.some((item) => item.post_id === post.id && item.user_id === userId),
        comments: visibleComments.filter((item) => item.post_id === post.id).slice(-3),
        rank: affinity - ageHours * .7 + (post.verified_visit ? 12 : 0),
      };
    }).sort((a, b) => b.rank - a.rank).slice(0, 80);

  let automaticItems: Record<string, unknown>[] = [];
  let cityKey: string | null = null;
  let eventPlaceIds: string[] = [];
  if (recommendations.length) {
    const placeIds = recommendations.map((place) => place.place_id).slice(0, MAX_CANDIDATES);
    const { data: catalogRows, error: cityError } = await db.from("gremlin_place_catalog")
      .select("place_id,city_key,city_name").in("place_id", placeIds).eq("state", "approved");
    if (cityError) throw cityError;
    const catalogByPlace = new Map((catalogRows || []).map((row) => [row.place_id, row]));
    cityKey = catalogByPlace.get(recommendations[0].place_id)?.city_key || null;
    eventPlaceIds = (catalogRows || []).filter((row) => !cityKey || row.city_key === cityKey)
      .map((row) => row.place_id).slice(0, MAX_CANDIDATES);
    if (cityKey) {
      const { data: batchId, error: batchError } = await feedStep("city_batch", () => db.rpc("gremlin_ensure_city_feed_batch", {
        p_city_key: cityKey,
      }));
      if (batchError) {
        console.error("gremlin-api feed city batch fallback", batchError);
        automaticItems = recommendations.slice(0, 14).map((place) => ({
          id: `fallback_${place.place_id}`,
          place_id: place.place_id,
          item_kind: "open_relevant",
          source_label: "Escolha do Gremlin",
          title: "Relevante perto de você",
          body: `${place.name} está entre as opções relevantes para este momento.`,
          rank_score: place.score,
          metadata: {},
          place,
          photos: place.photo_url ? [place.photo_url] : [],
          recommendation_reason: Array.isArray(place.reasons) ? place.reasons[0] || null : null,
        }));
      } else {
        const { data: baseItems, error: itemError } = await db.from("gremlin_city_feed_items")
        .select("id,place_id,item_kind,source_label,title,body,rank_score,metadata,created_at")
        .eq("batch_id", batchId).order("rank_score", { ascending: false }).limit(40);
        if (itemError) throw itemError;
        const automaticPlaceIds = [...new Set((baseItems || []).map((item) => item.place_id))];
        const { data: gallery, error: galleryError } = automaticPlaceIds.length
          ? await db.from("gremlin_place_media_assets")
            .select("id,place_id,public_url,media_role,is_primary,validated_at")
            .in("place_id", automaticPlaceIds).eq("validation_state", "valid")
            .not("public_url", "is", null).order("is_primary", { ascending: false })
            .order("validated_at", { ascending: false }).limit(Math.min(MAX_PLACE_MEDIA * automaticPlaceIds.length, 400))
          : { data: [], error: null };
        if (galleryError) throw galleryError;
        const recommendationByPlace = new Map(recommendations.map((place) => [place.place_id, place]));
        automaticItems = (baseItems || []).flatMap((item) => {
          const place = recommendationByPlace.get(item.place_id);
          if (!place) return [];
          const photos = (gallery || []).filter((media) => media.place_id === item.place_id)
            .map((media) => media.public_url).filter(Boolean).slice(0, 5);
          if (item.item_kind === "know_place" && photos.length < 3) return [];
          return [{
            ...item,
            place,
            photos,
            recommendation_reason: Array.isArray(place.reasons) ? place.reasons[0] || null : null,
            personalized_rank: Number(item.rank_score || 0) + Number(place.score || 0),
          }];
        }).sort((a, b) => Number(b.personalized_rank) - Number(a.personalized_rank));
      }
    }
  }

  const automaticLimit = enrichedPosts.length === 0 ? 14 : enrichedPosts.length < 5 ? 10 : enrichedPosts.length < 20 ? 7 : 4;
  automaticItems = automaticItems.slice(0, automaticLimit);
  const liveNearby = automaticItems.filter((item) => {
    const place = item.place as Record<string, unknown>;
    const pulse = place?.pulse as Record<string, unknown> | undefined;
    return item.item_kind === "live_movement" && pulse?.signal_type === "live" && Number(place?.distance_km) <= 5;
  }).length;
  const { data: eventRows, error: eventError } = eventPlaceIds.length
    ? await db.from("user_events").select("*").in("place_id", eventPlaceIds)
      .gte("expires_at", new Date().toISOString()).order("created_at", { ascending: false }).limit(30)
    : { data: [], error: null };
  if (eventError) throw eventError;
  const events = (eventRows || []).filter((event) =>
    access.canView(event.creator_id, event.visibility === "private" ? "private" : "public")
  );
  return {
    city_key: cityKey,
    summary: liveNearby > 0 ? `${liveNearby} ${liveNearby === 1 ? "lugar está" : "lugares estão"} movimentado${liveNearby === 1 ? "" : "s"} perto de você.` : "Atualizações recentes e lugares relevantes para este momento.",
    automatic_items: automaticItems,
    posts: enrichedPosts,
    events,
    community_share: enrichedPosts.length / Math.max(1, enrichedPosts.length + automaticItems.length),
    end_message: liveNearby > 0 ? "Você viu tudo que está acontecendo agora." : "Você viu todas as atualizações disponíveis.",
  };
}

async function profilePayload(db: Db, viewerId: string, targetId: string) {
  const [access, { data: profile }, { data: following }] = await Promise.all([
    socialAccess(db, viewerId),
    db.from("social_profiles").select("*").eq("user_id", targetId).maybeSingle(),
    db.from("gremlin_follows").select("followed_id").eq("follower_id", viewerId).eq("followed_id", targetId).maybeSingle(),
  ]);
  if (!profile || access.blockedIds.has(targetId)) throw new ApiError("profile_not_found", 404);
  const mine = viewerId === targetId;
  const friend = access.friendIds.has(targetId);
  if (!access.canView(targetId, profile.profile_visibility)) {
    throw new ApiError(profile.profile_visibility === "private" ? "profile_private" : "profile_friends_only", 403);
  }
  const [{ data: posts }, { data: visits }, { data: reviews }, { data: favorites }, { count: followers }, { count: followingCount }] = await Promise.all([
    db.from("gremlin_posts").select("*").eq("user_id", targetId).eq("status", "published").order("created_at", { ascending: false }).limit(30),
    db.from("gremlin_visits").select("id,place_id,visited_at,movement_level,visibility,place:places(name)").eq("user_id", targetId).order("visited_at", { ascending: false }).limit(100),
    db.from("gremlin_reviews").select("*").eq("user_id", targetId).eq("status", "published").order("created_at", { ascending: false }).limit(30),
    db.from("gremlin_favorites").select("place_id,created_at").eq("user_id", targetId).order("created_at", { ascending: false }).limit(100),
    db.from("gremlin_follows").select("*", { count: "exact", head: true }).eq("followed_id", targetId),
    db.from("gremlin_follows").select("*", { count: "exact", head: true }).eq("follower_id", targetId),
  ]);
  const eligibleIds = await eligiblePlaceSet(db, [
    ...(posts || []).map((row) => row.place_id),
    ...(visits || []).map((row) => row.place_id),
    ...(reviews || []).map((row) => row.place_id),
    ...(favorites || []).map((row) => row.place_id),
  ]);
  const safePosts = (posts || []).filter((row) => access.canView(row.user_id, row.visibility) &&
    (!row.place_id || eligibleIds.has(row.place_id)));
  const safeVisits = (visits || []).filter((row) => eligibleIds.has(row.place_id));
  const safeReviews = (reviews || []).filter((row) => eligibleIds.has(row.place_id));
  const safeFavorites = (favorites || []).filter((row) => eligibleIds.has(row.place_id));
  const showActivity = access.canView(targetId, profile.activity_visibility);
  const showStats = access.canView(targetId, profile.stats_visibility);
  return {
    profile,
    relationship: { friend, following: Boolean(following), mine },
    posts: showActivity ? safePosts : [],
    visits: showActivity ? safeVisits.filter((visit) => access.canView(targetId, visit.visibility)) : [],
    reviews: showActivity ? safeReviews : [],
    favorites: showActivity ? safeFavorites : [],
    stats: showStats ? {
      visits: safeVisits.length,
      reviews: safeReviews.length,
      favorites: safeFavorites.length,
      followers: followers || 0,
      following: followingCount || 0,
    } : null,
  };
}

async function getRoute(db: Db, auth: FirebaseIdentity, url: URL) {
  const action = url.searchParams.get("action") || "bootstrap";
  if (action === "location_context") {
    const latitudeValue = url.searchParams.get("lat"), longitudeValue = url.searchParams.get("lng");
    const latitude = Number(latitudeValue), longitude = Number(longitudeValue);
    if (latitudeValue === null || longitudeValue === null || !Number.isFinite(latitude) || !Number.isFinite(longitude) ||
      latitude < -85 || latitude > 85 || longitude < -180 || longitude > 180) {
      throw new ApiError("invalid_location");
    }
    await enforceRateLimit(db, auth.uid, "location_context", 60, 3600);
    const { data: candidates, error: candidatesError } = await db.rpc("gremlin_catalog_candidates", {
      p_lat: latitude,
      p_lng: longitude,
      p_radius_km: 25,
      p_query: "",
    });
    if (candidatesError) throw candidatesError;
    const nearby = ((candidates || []) as Record<string, unknown>[]).slice(0, 12).map((row) => ({
      placeId: String((row.place as Record<string, unknown> | undefined)?.place_id || ""),
      distanceKm: Number(row.distance_km),
    })).filter((row) => row.placeId && Number.isFinite(row.distanceKm));
    const placeIds = nearby.map((row) => row.placeId);
    const { data: catalog, error: catalogError } = placeIds.length
      ? await db.from("gremlin_place_catalog").select("place_id,city_key,city_name").in("place_id", placeIds).eq("state", "approved")
      : { data: [], error: null };
    if (catalogError) throw catalogError;
    const distanceByPlace = new Map(nearby.map((row) => [row.placeId, row.distanceKm]));
    const groups = new Map<string, { key: string; name: string; count: number; nearest: number }>();
    for (const row of catalog || []) {
      const name = cleanText(row.city_name, 100);
      const key = cleanText(row.city_key, 120);
      if (!name || name === "Cidade não identificada" || /^g2_-?\d+_-?\d+$/.test(name) || /^g2_-?\d+_-?\d+$/.test(key)) continue;
      const current = groups.get(key) || { key, name, count: 0, nearest: Number.POSITIVE_INFINITY };
      current.count += 1;
      current.nearest = Math.min(current.nearest, distanceByPlace.get(row.place_id) ?? Number.POSITIVE_INFINITY);
      groups.set(key, current);
    }
    const evidence = [...groups.values()].sort((a, b) => b.count - a.count || a.nearest - b.nearest);
    const winner = evidence[0];
    const totalEvidence = evidence.reduce((sum, item) => sum + item.count, 0);
    const resolved = winner && winner.nearest <= 25 && (winner.count >= 2 || winner.nearest <= 10);
    const highConfidence = resolved && winner.nearest <= 8 && winner.count >= 2 && winner.count / Math.max(1, totalEvidence) >= .6;
    return json({
      city_name: resolved ? winner.name : null,
      city_key: resolved ? winner.key : null,
      status: resolved ? "resolved" : "catalog_unavailable",
      confidence: highConfidence ? "high" : resolved ? "medium" : "none",
      evidence_count: resolved ? winner.count : 0,
      nearest_distance_km: resolved ? Math.round(winner.nearest * 10) / 10 : null,
    });
  }
  if (action === "catalog_status") {
    const latitudeValue = url.searchParams.get("lat"), longitudeValue = url.searchParams.get("lng");
    const latitude = Number(latitudeValue), longitude = Number(longitudeValue);
    if (latitudeValue === null || longitudeValue === null || !Number.isFinite(latitude) || !Number.isFinite(longitude) ||
      latitude < -85 || latitude > 85 || longitude < -180 || longitude > 180) {
      throw new ApiError("invalid_location");
    }
    const demandRegistration = await registerCityDemand(db, auth.uid, latitude, longitude);
    if (!demandRegistration?.area_key) throw new ApiError("rate_limited", 429);
    const areaKey = demandRegistration.area_key;
    const [{ data: demand, error: demandReadError }, { data: links, error: linksError }] = await Promise.all([
      db.from("gremlin_city_demands").select("status,last_error,last_discovery_at,next_discovery_at")
        .eq("area_key", areaKey).maybeSingle(),
      db.from("area_place_links").select("place_id").eq("area_key", areaKey).limit(2000),
    ]);
    if (demandReadError) throw demandReadError;
    if (linksError) throw linksError;
    const placeIds = (links || []).map((row) => row.place_id);
    const { data: catalog, error: catalogError } = placeIds.length
      ? await db.from("gremlin_place_catalog").select("state,state_reason").in("place_id", placeIds)
      : { data: [], error: null };
    if (catalogError) throw catalogError;
    const counts = (catalog || []).reduce((result: Record<string, number>, row) => {
      result[row.state] = (result[row.state] || 0) + 1;
      return result;
    }, {});
    return json({
      area_key: areaKey,
      discovery_status: demand?.status || "pending",
      candidate_count: placeIds.length,
      ready_count: counts.approved || 0,
      waiting_media_count: counts.hidden_no_media || 0,
      rejected_count: counts.rejected || 0,
      last_discovery_at: demand?.last_discovery_at || null,
      next_discovery_at: demand?.next_discovery_at || null,
      error: demand?.last_error || null,
    });
  }
  if (action === "recommendations" || action === "search") {
    let places = await recommendationPayload(db, auth.uid, url);
    if (action === "search") {
      let filters: Record<string, unknown> = {};
      try { filters = JSON.parse(url.searchParams.get("filters") || "{}"); } catch { /* ignored */ }
      places = places.filter((place) => {
        if (filters.open_now === true && place.open_now !== true) return false;
        if (Number(filters.max_distance_km) > 0 && (place.distance_km == null || place.distance_km > Number(filters.max_distance_km))) return false;
        if (Number(filters.min_rating) > 0 && Number(place.rating || 0) < Number(filters.min_rating)) return false;
        if (Number(filters.price_max) > 0 && place.price_tier != null && place.price_tier > Number(filters.price_max)) return false;
        if (Number(filters.pulse_min) > 0 && (place.pulse.level || 0) < Number(filters.pulse_min)) return false;
        if (filters.busy_now === true && !(place.pulse.signal_type === "live" && (place.pulse.level || 0) >= 3)) return false;
        if (filters.live_music === true && place.details.live_music !== true) return false;
        if (filters.accessible === true && place.details.accessible !== true) return false;
        if (filters.good_for_date === true && place.details.good_for_date !== true) return false;
        if (filters.good_for_family === true && place.details.good_for_family !== true) return false;
        if (filters.environment && place.details.environment && ![filters.environment, "both"].includes(place.details.environment)) return false;
        if ((filters.category || stringArray(filters.categories).length) && place.category_filter_match !== true) return false;
        if (Number(filters.max_travel_minutes) > 0 && Number(place.estimated_travel_minutes || Infinity) > Number(filters.max_travel_minutes)) return false;
        if (filters.events_today === true && place.event_today !== true) return false;
        return true;
      });
    }
    return json({ places });
  }
  if (action === "place") {
    const placeId = cleanText(url.searchParams.get("place_id"), 200);
    if (!placeId) throw new ApiError("missing_place_id");
    const { data: eligible, error: eligibilityError } = await db.rpc("gremlin_place_is_eligible", { requested_place_id: placeId });
    if (eligibilityError) throw eligibilityError;
    if (!eligible) throw new ApiError("place_not_found", 404);
    const [access, { data: place }, { data: details }, { data: reviews }, { data: posts }, { data: events }, { data: pulse }, { data: media }] = await Promise.all([
      socialAccess(db, auth.uid),
      db.from("places").select("place_id,name,business_status,latitude,longitude,rating,user_ratings_total,vicinity,formatted_address,short_formatted_address,primary_type,primary_type_display_name,types,google_maps_uri,website_uri,national_phone_number,price_level,regular_opening_hours,cover_photo_url,open_now").eq("place_id", placeId).maybeSingle(),
      db.from("gremlin_place_details").select("*").eq("place_id", placeId).maybeSingle(),
      db.from("gremlin_reviews").select("*").eq("place_id", placeId).eq("status", "published").order("created_at", { ascending: false }).limit(30),
      db.from("gremlin_posts").select("*").eq("place_id", placeId).eq("status", "published").order("created_at", { ascending: false }).limit(30),
      db.from("user_events").select("*").eq("place_id", placeId).gte("expires_at", new Date().toISOString()).order("starts_at").limit(30),
      db.rpc("gremlin_pulse_snapshot", { p_place_id: placeId }),
      db.from("gremlin_place_media_assets")
        .select("id,public_url,media_role,is_primary,validated_at")
        .eq("place_id", placeId).eq("validation_state", "valid")
        .not("public_url", "is", null).order("is_primary", { ascending: false })
        .order("validated_at", { ascending: false }).limit(MAX_PLACE_MEDIA),
    ]);
    if (!place) throw new ApiError("place_not_found", 404);
    const validMedia = media || [];
    const primaryMedia = validMedia[0];
    return json({
      place: {
        ...place,
        cover_photo_url: primaryMedia?.public_url || place.cover_photo_url,
        media_asset_id: primaryMedia?.id || null,
        place_media: validMedia,
      },
      details,
      reviews: (reviews || []).filter((review) => !access.blockedIds.has(review.user_id)),
      posts: (posts || []).filter((post) => access.canView(post.user_id, post.visibility)),
      events: (events || []).filter((event) =>
        access.canView(event.creator_id, event.visibility === "private" ? "private" : "public")
      ),
      pulse: pulse?.[0] || null,
    });
  }
  if (action === "feed") return json(await feedPayload(db, auth.uid, url));
  if (action === "profile") return json(await profilePayload(db, auth.uid, cleanText(url.searchParams.get("user_id"), 160) || auth.uid));
  if (action === "activities") {
    const { data, error } = await db.from("app_notifications").select("*").eq("recipient_id", auth.uid)
      .is("archived_at", null).order("created_at", { ascending: false }).limit(100);
    if (error) throw error;
    return json({ activities: data || [] });
  }
  const [{ data: preferences }, { data: favorites }, { data: visits }, { data: lists }, { data: blocked }, { count: unread }] = await Promise.all([
    db.from("gremlin_preferences").select("*").eq("user_id", auth.uid).maybeSingle(),
    db.from("gremlin_favorites").select("place_id,created_at").eq("user_id", auth.uid).order("created_at", { ascending: false }).limit(1000),
    db.from("gremlin_visits").select("*,place:places(name)").eq("user_id", auth.uid).order("visited_at", { ascending: false }).limit(100),
    db.from("gremlin_lists").select("*,gremlin_list_places(*)").eq("user_id", auth.uid).order("updated_at", { ascending: false }).limit(100),
    db.from("user_blocks").select("blocked_id,created_at").eq("blocker_id", auth.uid).limit(2000),
    db.from("app_notifications").select("*", { count: "exact", head: true }).eq("recipient_id", auth.uid).is("read_at", null).is("archived_at", null),
  ]);
  const safeIds = await eligiblePlaceSet(db, [
    ...(favorites || []).map((row) => row.place_id),
    ...(visits || []).map((row) => row.place_id),
    ...(lists || []).flatMap((row) => Array.isArray(row.gremlin_list_places)
      ? row.gremlin_list_places.map((item: Record<string, unknown>) => item.place_id) : []),
  ]);
  const safeFavorites = (favorites || []).filter((row) => safeIds.has(row.place_id));
  const safeVisits = (visits || []).filter((row) => safeIds.has(row.place_id));
  const safeLists = (lists || []).map((row) => ({
    ...row,
    gremlin_list_places: Array.isArray(row.gremlin_list_places)
      ? row.gremlin_list_places.filter((item: Record<string, unknown>) => safeIds.has(String(item.place_id))) : [],
  }));
  const { data: me } = await db.from("social_profiles").select("*").eq("user_id", auth.uid).single();
  return json({ me, preferences, favorites: safeFavorites, visits: safeVisits, lists: safeLists, blocked: blocked || [], unread: unread || 0, guest: auth.guest });
}

async function notify(db: Db, recipientId: string, type: string, title: string, body: string, data: Record<string, unknown>, dedupeKey: string) {
  const { error } = await db.from("app_notifications").insert({ recipient_id: recipientId, type, title, body, data, dedupe_key: dedupeKey });
  if (error && error.code !== "23505") throw error;
}

async function postRoute(db: Db, auth: FirebaseIdentity, body: Record<string, unknown>) {
  const action = cleanText(body.action, 80);
  const now = new Date().toISOString();
  const mutationLimits: Record<string, [number, number]> = {
    save_preferences: [20, 3600], signal: [600, 3600], media_failure: [60, 3600],
    toggle_favorite: [180, 3600], confirm_visit: [20, 3600], create_review: [10, 3600],
    prepare_upload: [20, 3600], cancel_upload: [30, 3600], create_post: [10, 3600], toggle_like: [180, 3600],
    comment: [60, 3600], toggle_follow: [60, 3600], create_list: [30, 3600],
    add_to_list: [120, 3600], update_profile: [20, 3600], update_privacy: [20, 3600],
    block: [30, 3600], unblock: [30, 3600], report: [20, 3600],
  };
  const mutationLimit = mutationLimits[action];
  if (mutationLimit) await enforceRateLimit(db, auth.uid, `mutation_${action}`, mutationLimit[0], mutationLimit[1]);
  if (action === "save_preferences") {
    const atmosphere = ["quiet", "busy", "balanced"].includes(String(body.atmosphere)) ? String(body.atmosphere) : "balanced";
    const priceMin = Math.max(1, Math.min(4, Number(body.price_min || 1)));
    const priceMax = Math.max(priceMin, Math.min(4, Number(body.price_max || 4)));
    const payload = {
      user_id: auth.uid,
      favorite_categories: [],
      favorite_cuisines: stringArray(body.favorite_cuisines),
      favorite_music: stringArray(body.favorite_music),
      atmosphere,
      price_min: priceMin,
      price_max: priceMax,
      max_distance_km: Math.max(1, Math.min(250, Number(body.max_distance_km || 15))),
      usual_companions: stringArray(body.usual_companions, 8),
      excluded_categories: stringArray(body.excluded_categories),
      accessibility_required: body.accessibility_required === true,
      updated_at: now,
    };
    const { data, error } = await db.from("gremlin_preferences").upsert(payload).select().single();
    if (error) throw error;
    const { error: profileError } = await db.from("social_profiles").update({ onboarding_completed: true, updated_at: now }).eq("user_id", auth.uid);
    if (profileError) throw profileError;
    return json({ preferences: data });
  }
  if (action === "signal") {
    const allowed = ["impression", "view", "dwell", "accepted", "dismissed", "disliked", "search", "filter", "route_opened"];
    const signalType = cleanText(body.signal_type, 40);
    if (!allowed.includes(signalType)) throw new ApiError("invalid_signal");
    const eventId = cleanText(body.event_id, 80) || crypto.randomUUID();
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(eventId)) {
      throw new ApiError("invalid_event_id");
    }
    const signal = {
      user_id: auth.uid,
      place_id: cleanText(body.place_id, 200) || null,
      event_id: eventId,
      signal_type: signalType,
      context_intent: cleanText(body.context_intent, 80) || null,
      reason: cleanText(body.reason, 240) || null,
      dwell_ms: body.dwell_ms == null ? null : Math.max(0, Number(body.dwell_ms)),
      metadata: typeof body.metadata === "object" && body.metadata ? body.metadata : {},
    };
    const { error } = await db.from("gremlin_recommendation_signals").insert(signal);
    if (error && !(eventId && error.code === "23505")) throw error;
    return json({ ok: true }, 201);
  }
  if (action === "media_failure") {
    const mediaAssetId = cleanText(body.media_asset_id, 80);
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(mediaAssetId)) {
      throw new ApiError("invalid_media_asset");
    }
    const status = Number(body.http_status);
    const { data: report, error } = await db.rpc("gremlin_report_media_failure", {
      p_user_id: auth.uid,
      p_event_id: cleanText(body.event_id, 128) || crypto.randomUUID(),
      p_media_asset_id: mediaAssetId,
      p_http_status: Number.isInteger(status) && status >= 100 && status <= 599 ? status : null,
      p_failure_kind: cleanText(body.failure_kind, 40) || "load_failed",
    });
    if (error) throw error;
    return json({ accepted: report?.accepted === true, hidden: false });
  }
  if (action === "toggle_favorite") {
    const placeId = cleanText(body.place_id, 200);
    if (!placeId) throw new ApiError("missing_place_id");
    await requireEligiblePlace(db, placeId);
    const { data: favorite, error } = await db.rpc("gremlin_toggle_favorite", { p_user_id: auth.uid, p_place_id: placeId });
    if (error) throw error;
    return json({ favorite: favorite === true });
  }
  if (action === "confirm_visit") {
    const placeId = cleanText(body.place_id, 200);
    if (!placeId) throw new ApiError("missing_place_id");
    await requireEligiblePlace(db, placeId);
    const verifiedPresence = await hasVerifiedPresence(db, auth.uid, placeId);
    const method = verifiedPresence ? "location" : "user";
    const movement = Number(body.movement_level);
    const { data: visit, error } = await db.from("gremlin_visits").insert({
      user_id: auth.uid,
      place_id: placeId,
      visited_at: body.visited_at ? new Date(String(body.visited_at)).toISOString() : now,
      confirmation_method: method,
      companions: stringArray(body.companions, 8),
      movement_level: verifiedPresence && movement >= 1 && movement <= 4 ? movement : null,
      visibility: ["public", "friends", "private"].includes(String(body.visibility)) ? String(body.visibility) : "friends",
    }).select().single();
    if (error) throw error;
    if (verifiedPresence && movement >= 1 && movement <= 4) {
      await db.from("gremlin_pulse_reports").insert({ user_id: auth.uid, place_id: placeId, visit_id: visit.id, movement_level: movement });
    }
    await db.from("gremlin_recommendation_signals").insert({ user_id: auth.uid, place_id: placeId, signal_type: "visit_confirmed" });
    return json({ visit }, 201);
  }
  if (action === "create_review") {
    const placeId = cleanText(body.place_id, 200);
    const rating = Number(body.rating);
    if (!placeId || rating < 1 || rating > 5) throw new ApiError("invalid_review");
    await requireEligiblePlace(db, placeId);
    const requestedVisitId = cleanText(body.visit_id, 80) || null;
    const visitId = await resolveVerifiedVisit(db, auth.uid, placeId, requestedVisitId);
    const movement = Number(body.movement_level);
    const ratingValue = (key: string) => {
      const value = Number(body[key]);
      return value >= 1 && value <= 5 ? value : null;
    };
    const { data: review, error } = await db.from("gremlin_reviews").insert({
      user_id: auth.uid, place_id: placeId, visit_id: visitId, rating,
      service_rating: ratingValue("service_rating"), ambience_rating: ratingValue("ambience_rating"),
      price_rating: ratingValue("price_rating"), experience_rating: ratingValue("experience_rating"),
      body: cleanText(body.body, 2000), movement_level: visitId && movement >= 1 && movement <= 4 ? movement : null,
      recommended_for: stringArray(body.recommended_for, 12), verified_visit: Boolean(visitId),
    }).select().single();
    if (error) throw error;
    if (visitId && movement >= 1 && movement <= 4) {
      await db.from("gremlin_pulse_reports").insert({ user_id: auth.uid, place_id: placeId, visit_id: visitId, movement_level: movement });
    }
    await db.from("gremlin_recommendation_signals").insert({ user_id: auth.uid, place_id: placeId, signal_type: "reviewed" });
    return json({ review }, 201);
  }
  if (action === "prepare_upload") {
    const mediaType = body.media_type === "video" ? "video" : "image";
    const mimeType = cleanText(body.mime_type, 80).toLowerCase();
    const byteSize = Number(body.byte_size);
    const eventId = cleanText(body.event_id, 128) || crypto.randomUUID();
    const { data: reservation, error: reservationError } = await db.rpc("gremlin_reserve_upload", {
      p_user_id: auth.uid,
      p_event_id: eventId,
      p_media_type: mediaType,
      p_mime_type: mimeType,
      p_bytes: byteSize,
    });
    if (reservationError) throw reservationError;
    const path = String(reservation.storage_path);
    const { data, error } = await db.storage.from("gremlin-media").createSignedUploadUrl(path);
    if (error) throw error;
    return json({
      path,
      reservation_id: reservation.id,
      token: data.token,
      signed_url: data.signedUrl,
      media_type: mediaType,
    });
  }
  if (action === "create_post") {
    const placeId = cleanText(body.place_id, 200);
    if (!placeId) throw new ApiError("place_required");
    await requireEligiblePlace(db, placeId);
    const movement = Number(body.movement_level);
    if (!Number.isInteger(movement) || movement < 1 || movement > 4) throw new ApiError("movement_required");
    const requestedVisitId = cleanText(body.visit_id, 80) || null;
    const visitId = await resolveVerifiedVisit(db, auth.uid, placeId, requestedVisitId);
    if (!visitId) throw new ApiError("verified_presence_required", 403);
    const text = cleanText(body.body, 2200);
    const paths = stringArray(body.media_paths, 10, 500).filter((path) => path.startsWith(`${auth.uid}/`));
    const reservationIds = stringArray(body.media_reservation_ids, 10, 80);
    if (paths.length !== reservationIds.length) throw new ApiError("invalid_media_reservations");
    if (!text && !paths.length) throw new ApiError("empty_post");
    const completedReservations: Array<{ id: string; storage_path: string; media_type: string }> = [];
    for (let index = 0; index < paths.length; index += 1) {
      const path = paths[index];
      const prefix = `${auth.uid}/`;
      const fileName = path.slice(prefix.length);
      if (!fileName || fileName.includes("/")) throw new ApiError("invalid_media_path");
      const reservationId = reservationIds[index];
      if (!/^[0-9a-f-]{36}$/i.test(reservationId)) throw new ApiError("invalid_media_reservations");
      const { data: completed, error: completeError } = await db.rpc("gremlin_complete_upload", {
        p_user_id: auth.uid,
        p_reservation_id: reservationId,
      });
      if (completeError || completed?.storage_path !== path) throw new ApiError("media_upload_invalid");
      completedReservations.push(completed);
    }
    const { data: post, error } = await db.from("gremlin_posts").insert({
      user_id: auth.uid, place_id: placeId, visit_id: visitId, body: text,
      visibility: ["public", "friends", "private"].includes(String(body.visibility)) ? String(body.visibility) : "public",
      movement_level: movement, proximity_confirmed: false,
      location_distance_m: null, verified_visit: Boolean(visitId),
    }).select().single();
    if (error) throw error;
    if (paths.length) {
      const { error: mediaError } = await db.from("gremlin_post_media").insert(completedReservations.map((reservation, index) => ({
        post_id: post.id,
        storage_path: reservation.storage_path,
        media_type: reservation.media_type,
        upload_reservation_id: reservation.id,
        sort_order: index,
      })));
      if (mediaError) {
        await db.from("gremlin_posts").delete().eq("id", post.id).eq("user_id", auth.uid);
        throw mediaError;
      }
    }
    if (visitId) {
      await db.from("gremlin_pulse_reports").insert({
        user_id: auth.uid, place_id: placeId, visit_id: visitId, movement_level: movement,
      });
    }
    await db.from("gremlin_recommendation_signals").insert({ user_id: auth.uid, place_id: placeId, signal_type: "posted" });
    return json({ post }, 201);
  }
  if (action === "toggle_like") {
    const postId = cleanText(body.post_id, 80);
    const post = await requireVisiblePost(db, auth.uid, postId);
    const { data: existing } = await db.from("gremlin_post_likes").select("post_id").eq("post_id", postId).eq("user_id", auth.uid).maybeSingle();
    if (existing) await db.from("gremlin_post_likes").delete().eq("post_id", postId).eq("user_id", auth.uid);
    else {
      await db.from("gremlin_post_likes").insert({ post_id: postId, user_id: auth.uid });
      if (post.user_id !== auth.uid) await notify(db, post.user_id, "like", "Curtiram sua publicação", `${auth.name} curtiu sua publicação.`, { post_id: postId, sender_id: auth.uid }, `like:${postId}:${auth.uid}`);
    }
    return json({ liked: !existing });
  }
  if (action === "comment") {
    const postId = cleanText(body.post_id, 80);
    const commentText = cleanText(body.body, 1000);
    if (!commentText) throw new ApiError("empty_comment");
    const post = await requireVisiblePost(db, auth.uid, postId);
    const { data: comment, error } = await db.from("gremlin_post_comments").insert({ post_id: postId, user_id: auth.uid, body: commentText }).select().single();
    if (error) throw error;
    if (post.user_id !== auth.uid) await notify(db, post.user_id, "comment", "Novo comentário", `${auth.name} comentou sua publicação.`, { post_id: postId, comment_id: comment.id, sender_id: auth.uid }, `comment:${comment.id}`);
    return json({ comment }, 201);
  }
  if (action === "toggle_follow") {
    const target = cleanText(body.user_id, 160);
    if (!target || target === auth.uid) throw new ApiError("invalid_target");
    const access = await socialAccess(db, auth.uid);
    if (access.blockedIds.has(target)) throw new ApiError("blocked", 403);
    const { data: targetProfile, error: profileError } = await db.from("social_profiles")
      .select("profile_visibility").eq("user_id", target).maybeSingle();
    if (profileError) throw profileError;
    if (!targetProfile || !access.canView(target, targetProfile.profile_visibility)) throw new ApiError("profile_not_found", 404);
    const { data: existing } = await db.from("gremlin_follows").select("followed_id").eq("follower_id", auth.uid).eq("followed_id", target).maybeSingle();
    if (existing) await db.from("gremlin_follows").delete().eq("follower_id", auth.uid).eq("followed_id", target);
    else {
      await db.from("gremlin_follows").insert({ follower_id: auth.uid, followed_id: target });
      await notify(db, target, "follow", "Novo seguidor", `${auth.name} começou a seguir você.`, { sender_id: auth.uid }, `follow:${auth.uid}:${target}`);
    }
    return json({ following: !existing });
  }
  if (action === "create_list") {
    const name = cleanText(body.name, 80);
    if (!name) throw new ApiError("invalid_list");
    const { data, error } = await db.from("gremlin_lists").insert({
      user_id: auth.uid, name, description: cleanText(body.description, 300),
      visibility: ["public", "friends", "private"].includes(String(body.visibility)) ? String(body.visibility) : "private",
    }).select().single();
    if (error) throw error;
    return json({ list: data }, 201);
  }
  if (action === "add_to_list") {
    const listId = cleanText(body.list_id, 80);
    const placeId = cleanText(body.place_id, 200);
    const { data: list } = await db.from("gremlin_lists").select("id").eq("id", listId).eq("user_id", auth.uid).maybeSingle();
    if (!list || !placeId) throw new ApiError("list_not_found", 404);
    await requireEligiblePlace(db, placeId);
    const { error } = await db.from("gremlin_list_places").upsert({ list_id: listId, place_id: placeId, note: cleanText(body.note, 300) });
    if (error) throw error;
    await db.from("gremlin_lists").update({ updated_at: now }).eq("id", listId);
    return json({ ok: true });
  }
  if (action === "update_profile" || action === "update_privacy") {
    const update: Record<string, unknown> = { updated_at: now };
    if (action === "update_profile") {
      const displayName = cleanText(body.display_name, 80);
      if (displayName) update.display_name = displayName;
      update.bio = cleanText(body.bio, 160);
      update.city = cleanText(body.city, 100) || null;
      if (body.avatar_url) update.avatar_url = cleanText(body.avatar_url, 1200);
    } else {
      for (const key of ["profile_visibility", "activity_visibility", "stats_visibility"]) {
        if (["public", "friends", "private"].includes(String(body[key]))) update[key] = body[key];
      }
      if (typeof body.searchable === "boolean") update.searchable = body.searchable;
    }
    const { data, error } = await db.from("social_profiles").update(update).eq("user_id", auth.uid).select().single();
    if (error) throw error;
    return json({ profile: data });
  }
  if (action === "block" || action === "unblock") {
    const target = cleanText(body.user_id, 160);
    if (!target || target === auth.uid) throw new ApiError("invalid_target");
    if (action === "block") {
      await db.from("user_blocks").upsert({ blocker_id: auth.uid, blocked_id: target });
      await db.from("gremlin_follows").delete().or(`and(follower_id.eq.${auth.uid},followed_id.eq.${target}),and(follower_id.eq.${target},followed_id.eq.${auth.uid})`);
      await db.from("user_friendships").delete().or(`and(user_id.eq.${auth.uid},friend_id.eq.${target}),and(user_id.eq.${target},friend_id.eq.${auth.uid})`);
    } else await db.from("user_blocks").delete().eq("blocker_id", auth.uid).eq("blocked_id", target);
    return json({ blocked: action === "block" });
  }
  if (action === "report") {
    const contentType = cleanText(body.content_type, 30);
    const allowed = ["user", "message", "story", "event", "post", "comment", "review", "place"];
    const reason = cleanText(body.reason, 500);
    if (!allowed.includes(contentType) || reason.length < 3) throw new ApiError("invalid_report");
    if (contentType === "post") await requireVisiblePost(db, auth.uid, cleanText(body.content_id, 160));
    const { error } = await db.from("content_reports").insert({
      reporter_id: auth.uid,
      reported_user_id: cleanText(body.user_id, 160) || null,
      content_type: contentType,
      content_id: cleanText(body.content_id, 160) || null,
      reason,
    });
    if (error) throw error;
    return json({ ok: true }, 201);
  }
  throw new ApiError("unknown_action", 404);
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  let db: Db | null = null;
  try {
    const auth = await firebaseUser(req);
    db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    await ensureProfile(db, auth);
    if (req.method === "GET") return await getRoute(db, auth, new URL(req.url));
    if (req.method === "POST") return await postRoute(db, auth, await req.json());
    return json({ error: "method_not_allowed" }, 405);
  } catch (error) {
    const status = error instanceof ApiError ? error.status : 500;
    const message = errorMessage(error);
    console.error("gremlin-api", error);
    if (db && status >= 500) {
      const action = new URL(req.url).searchParams.get("action") || req.method.toLowerCase();
      try {
        await db.from("gremlin_internal_error_logs").insert({
          operation: action,
          error_message: message.slice(0, 1000),
        });
      } catch { /* Preserve the original response if diagnostics fail. */ }
    }
    return json({ error: error instanceof ApiError ? message : "internal_error" }, status);
  }
});
