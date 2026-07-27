import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const FIREBASE_WEB_API_KEY = "AIzaSyC2zq58NsiDheJzyM4fAUsMmGYemLBbysI";
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
const radius = 2000;
const earth = 6378137;

async function firebaseUid(req: Request) {
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) throw new Error("missing_token");
  const response = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${FIREBASE_WEB_API_KEY}`, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ idToken: token }) });
  const payload = await response.json();
  const uid = payload.users?.[0]?.localId;
  if (!response.ok || !uid) throw new Error("invalid_token");
  return String(uid);
}

function cellFor(latitude: number, longitude: number) {
  const lat = Math.max(-85, Math.min(85, latitude));
  const x = earth * longitude * Math.PI / 180;
  const y = earth * Math.log(Math.tan(Math.PI / 4 + lat * Math.PI / 360));
  const xi = Math.floor(x / radius), yi = Math.floor(y / radius);
  const cx = (xi + .5) * radius, cy = (yi + .5) * radius;
  return { key: `g2_${xi}_${yi}`, lat: (2 * Math.atan(Math.exp(cy / earth)) - Math.PI / 2) * 180 / Math.PI, lng: cx / earth * 180 / Math.PI };
}

async function edgeSecret(db: ReturnType<typeof createClient>, name: string) {
  const { data, error } = await db.rpc("get_edge_secret", { p_name: name });
  if (error || !data) throw new Error("provider_not_configured");
  return String(data);
}

async function persistPlace(db: ReturnType<typeof createClient>, place: any, areaKey: string) {
  const location = place.location || {};
  const name = place.displayName?.text || "Sem nome";
  const row = {
    place_id: place.id, name, business_status: place.businessStatus ?? null,
    international_phone_number: place.internationalPhoneNumber ?? null, national_phone_number: place.nationalPhoneNumber ?? null,
    latitude: location.latitude ?? null, longitude: location.longitude ?? null, rating: place.rating ?? null,
    user_ratings_total: place.userRatingCount ?? null, vicinity: place.shortFormattedAddress ?? null,
    formatted_address: place.formattedAddress ?? null, short_formatted_address: place.shortFormattedAddress ?? null,
    primary_type: place.primaryType ?? null, primary_type_display_name: place.primaryTypeDisplayName?.text ?? null,
    types: place.types || [], google_maps_uri: place.googleMapsUri ?? null, website_uri: place.websiteUri ?? null,
    price_level: place.priceLevel ?? null, utc_offset_minutes: place.utcOffsetMinutes ?? null,
    regular_opening_hours: place.regularOpeningHours ?? null, current_opening_hours: place.currentOpeningHours ?? null,
    source_area_key: areaKey, raw_json: place, google_data_fetched_at: new Date().toISOString(), updated_at: new Date().toISOString(),
  };
  const { error } = await db.from("places").upsert(row, { onConflict: "place_id" });
  if (error) throw error;
  await db.from("area_place_links").upsert({ area_key: areaKey, place_id: place.id }, { onConflict: "area_key,place_id" });
  await db.from("place_types").delete().eq("place_id", place.id);
  if (Array.isArray(place.types) && place.types.length) await db.from("place_types").insert(place.types.map((type: string) => ({ place_id: place.id, type })));
  await db.from("place_photos").delete().eq("place_id", place.id);
  const photos = Array.isArray(place.photos) ? place.photos : [];
  if (photos.length) await db.from("place_photos").insert(photos.map((photo: any, sort: number) => ({
    place_id: place.id, photo_reference: photo.name, photo_name: photo.name, height: photo.heightPx ?? null, width: photo.widthPx ?? null,
    html_attributions: photo.authorAttributions || [], author_attributions: photo.authorAttributions || [],
    google_maps_uri: photo.googleMapsUri ?? null, flag_content_uri: photo.flagContentUri ?? null, sort_order: sort,
  })));
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  try {
    await firebaseUid(req);
    if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
    const body = await req.json();
    const latitude = Number(body.latitude), longitude = Number(body.longitude);
    if (!Number.isFinite(latitude) || !Number.isFinite(longitude) || latitude < -85 || latitude > 85 || longitude < -180 || longitude > 180) return json({ error: "invalid_location" }, 400);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, { auth: { persistSession: false } });
    const cell = cellFor(latitude, longitude);
    const { data: claimed, error: claimError } = await db.rpc("claim_area_mapping", { p_area_key: cell.key, p_center_lat: cell.lat, p_center_lng: cell.lng, p_radius_m: radius });
    if (claimError) throw claimError;
    if (!claimed) {
      const { data: area } = await db.from("area_cache").select("status,places_count").eq("area_key", cell.key).maybeSingle();
      return json({ area_key: cell.key, places_saved: area?.places_count || 0, google_search_executed: false, status: area?.status || "mapping" }, area?.status === "mapped" ? 200 : 202);
    }
    try {
      const key = await edgeSecret(db, "GOOGLE_PLACES_API_KEY");
      const response = await fetch("https://places.googleapis.com/v1/places:searchNearby", {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-Goog-Api-Key": key, "X-Goog-FieldMask": "places.id,places.displayName,places.formattedAddress,places.shortFormattedAddress,places.location,places.types,places.primaryType,places.primaryTypeDisplayName,places.businessStatus,places.rating,places.userRatingCount,places.regularOpeningHours,places.currentOpeningHours,places.utcOffsetMinutes,places.photos,places.googleMapsUri,places.websiteUri,places.internationalPhoneNumber,places.nationalPhoneNumber,places.priceLevel" },
        body: JSON.stringify({ languageCode: "pt-BR", includedTypes: ["bar", "night_club"], maxResultCount: 20, rankPreference: "POPULARITY", locationRestriction: { circle: { center: { latitude: cell.lat, longitude: cell.lng }, radius } } }),
      });
      const result = await response.json();
      if (!response.ok) throw new Error(`google_${response.status}`);
      const places = Array.isArray(result.places) ? result.places : [];
      for (const place of places) await persistPlace(db, place, cell.key);
      await db.rpc("complete_area_mapping", { p_area_key: cell.key, p_places_count: places.length });
      return json({ area_key: cell.key, places_saved: places.length, google_search_executed: true, status: "mapped" });
    } catch (error) {
      await db.rpc("fail_area_mapping", { p_area_key: cell.key, p_error: error instanceof Error ? error.message.slice(0, 500) : "mapping_failed" });
      throw error;
    }
  } catch (error) {
    const message = error instanceof Error ? error.message : "unknown_error";
    return json({ error: message }, message.includes("token") ? 401 : 500);
  }
});
