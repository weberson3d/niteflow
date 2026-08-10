import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { ...cors, "Content-Type": "application/json" },
  });
const radius = 2000;
const earth = 6378137;
const photoBucket = "place-photos";
const minimumPhotoBytes = 20_000;
const maximumPhotoBytes = 10_000_000;
const providerFetchTimeoutMs = 15_000;
const objectCheckTimeoutMs = 8_000;
const maxMediaPlaces = 40;
const maxPhotoCandidatesPerPlace = 6;
const maxPhotosPerPlace = 3;
const mediaConcurrency = 3;
const photoProviderOperation = "photo_media";
const allowedPhotoTypes = new Set(["image/jpeg", "image/png", "image/webp"]);

function errorMessage(error: unknown): string {
  if (error instanceof Error) return error.message;
  if (error && typeof error === "object") {
    const value = error as Record<string, unknown>;
    return [value.message, value.code, value.details].map((item) =>
      String(item || "").trim()
    ).filter(Boolean).join(" | ").slice(0, 500) || "unknown_error";
  }
  return String(error || "unknown_error").slice(0, 500);
}

const googleFields = [
  "id",
  "displayName",
  "formattedAddress",
  "shortFormattedAddress",
  "location",
  "types",
  "primaryType",
  "primaryTypeDisplayName",
  "businessStatus",
  "rating",
  "userRatingCount",
  "regularOpeningHours",
  "currentOpeningHours",
  "utcOffsetMinutes",
  "photos",
  "googleMapsUri",
  "websiteUri",
  "priceLevel",
];

const discoveryGroups = [
  {
    key: "food_drink",
    types: [
      "bar",
      "restaurant",
      "cafe",
      "bakery",
      "dessert_shop",
      "ice_cream_shop",
      "sushi_restaurant",
      "pizza_restaurant",
      "hamburger_restaurant",
      "night_club",
      "live_music_venue",
    ],
  },
  {
    key: "culture",
    types: [
      "museum",
      "movie_theater",
      "cultural_center",
      "performing_arts_theater",
      "concert_hall",
      "art_gallery",
    ],
  },
  {
    key: "outdoors_attractions",
    types: [
      "park",
      "tourist_attraction",
      "plaza",
      "observation_deck",
      "zoo",
      "aquarium",
    ],
  },
  {
    key: "entertainment_events",
    types: [
      "shopping_mall",
      "event_venue",
      "amusement_center",
      "amusement_park",
      "bowling_alley",
    ],
  },
] as const;

function requireServiceRole(req: Request): void {
  const supplied = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "")
    .trim();
  const expected = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();
  if (!expected || !supplied || supplied !== expected) {
    throw new Error("service_role_required");
  }
}

function cellFor(latitude: number, longitude: number) {
  const lat = Math.max(-85, Math.min(85, latitude));
  const x = earth * longitude * Math.PI / 180;
  const y = earth * Math.log(Math.tan(Math.PI / 4 + lat * Math.PI / 360));
  const xi = Math.floor(x / radius), yi = Math.floor(y / radius);
  const cx = (xi + .5) * radius, cy = (yi + .5) * radius;
  return {
    key: `g2_${xi}_${yi}`,
    lat: (2 * Math.atan(Math.exp(cy / earth)) - Math.PI / 2) * 180 / Math.PI,
    lng: cx / earth * 180 / Math.PI,
  };
}

async function edgeSecret(db: any, name: string) {
  const { data, error } = await db.rpc("get_edge_secret", { p_name: name });
  if (error || !data) throw new Error("provider_not_configured");
  return String(data);
}

async function sha256(bytes: ArrayBuffer): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(
    new Uint8Array(digest),
    (byte) => byte.toString(16).padStart(2, "0"),
  ).join("");
}

async function sha256Text(value: string): Promise<string> {
  return await sha256(new TextEncoder().encode(value).buffer);
}

function photoContentType(response: Response): string {
  return String(response.headers.get("content-type") || "").split(";")[0].trim()
    .toLowerCase();
}

function declaredPhotoBytes(response: Response): number | null {
  const value = response.headers.get("content-length");
  if (value === null || !/^\d+$/.test(value.trim())) return null;
  return Number(value);
}

function assertPhotoHeaders(response: Response, allowPartial = false): string {
  const contentType = photoContentType(response);
  if (!allowedPhotoTypes.has(contentType)) {
    throw new Error("google_photo_invalid_content_type");
  }
  const byteSize = declaredPhotoBytes(response);
  if (byteSize !== null && byteSize > maximumPhotoBytes) {
    throw new Error("google_photo_too_large");
  }
  if (!allowPartial && byteSize !== null && byteSize < minimumPhotoBytes) {
    throw new Error("google_photo_too_small");
  }
  return contentType;
}

async function boundedPhotoBytes(response: Response): Promise<ArrayBuffer> {
  const contentType = assertPhotoHeaders(response);
  if (!response.body) throw new Error("google_photo_body_missing");
  const reader = response.body.getReader();
  const chunks: Uint8Array[] = [];
  let byteSize = 0;
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      byteSize += value.byteLength;
      if (byteSize > maximumPhotoBytes) {
        throw new Error("google_photo_too_large");
      }
      chunks.push(value);
    }
  } catch (error) {
    await reader.cancel().catch(() => undefined);
    throw error;
  }
  if (byteSize < minimumPhotoBytes) throw new Error("google_photo_too_small");
  const bytes = new Uint8Array(byteSize);
  let offset = 0;
  for (const chunk of chunks) {
    bytes.set(chunk, offset);
    offset += chunk.byteLength;
  }
  const validSignature = contentType === "image/jpeg"
    ? bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[byteSize - 2] === 0xff &&
      bytes[byteSize - 1] === 0xd9
    : contentType === "image/png"
    ? bytes.slice(0, 8).every((byte, index) =>
      byte === [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a][index]
    )
    : String.fromCharCode(...bytes.slice(0, 4)) === "RIFF" &&
      String.fromCharCode(...bytes.slice(8, 12)) === "WEBP";
  if (!validSignature) throw new Error("google_photo_invalid_signature");
  return bytes.buffer;
}

async function verifiedStoredMediaUrl(
  db: any,
  media: any,
): Promise<string | null> {
  const bucket = String(media?.storage_bucket || "").trim();
  const path = String(media?.storage_path || "").trim();
  if (!bucket || !path) return null;
  const publicUrl = String(
    db.storage.from(bucket).getPublicUrl(path).data.publicUrl || "",
  ).trim();
  if (!publicUrl) return null;
  try {
    const response = await fetch(publicUrl, {
      method: "HEAD",
      signal: AbortSignal.timeout(objectCheckTimeoutMs),
    });
    if (!response.ok) return null;
    assertPhotoHeaders(response);
    return publicUrl;
  } catch {
    return null;
  }
}

type MediaAsset = {
  id: string;
  public_url: string;
  media_role: string;
  is_primary: boolean;
};

type PhotoIngestResult =
  | { status: "created" | "existing"; asset: MediaAsset }
  | { status: "blocked" | "duplicate" | "rejected"; asset?: MediaAsset };

async function ingestGooglePhoto(
  db: any,
  place: any,
  photo: any,
  googleKey: string,
  hasPrimary: boolean,
): Promise<PhotoIngestResult> {
  const photoName = String(photo?.name || "").trim();
  if (!place?.id || !photoName) return { status: "rejected" };
  const { data: photoRecord, error: photoRecordError } = await db.from(
    "place_photos",
  )
    .select("id")
    .eq("photo_name", photoName)
    .eq("place_id", place.id)
    .maybeSingle();
  if (photoRecordError) throw photoRecordError;
  if (!photoRecord) throw new Error("google_photo_record_missing");

  const { data: previousAsset, error: previousAssetError } = await db.from(
    "gremlin_place_media_assets",
  )
    .select(
      "id,public_url,media_role,is_primary,storage_bucket,storage_path,content_hash,validation_state,validated_at,failure_count",
    )
    .eq("provider_photo_id", photoRecord.id)
    .maybeSingle();
  if (previousAssetError) throw previousAssetError;
  const verifiedPreviousUrl = previousAsset?.validation_state === "valid"
    ? await verifiedStoredMediaUrl(db, previousAsset)
    : null;
  if (verifiedPreviousUrl) {
    return {
      status: "existing",
      asset: {
        id: previousAsset.id,
        public_url: verifiedPreviousUrl,
        media_role: previousAsset.media_role,
        is_primary: previousAsset.is_primary,
      },
    };
  }
  if (
    previousAsset?.validation_state === "invalid" && previousAsset.validated_at
  ) return { status: "rejected" };
  if (previousAsset?.validation_state === "valid") {
    const { error: brokenError } = await db.from("gremlin_place_media_assets")
      .update({
        validation_state: "broken",
        validation_reason: "stored_object_verification_failed",
        is_primary: false,
        failure_count: Number(previousAsset.failure_count || 0) + 1,
        next_check_at: new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString(),
        updated_at: new Date().toISOString(),
      }).eq("id", previousAsset.id);
    if (brokenError) throw brokenError;
  }

  const scopeHash = await sha256Text(photoName);
  const callStartedAt = Date.now();
  const { data: claim, error: claimError } = await db.rpc(
    "gremlin_claim_provider_call",
    {
      p_provider: "google_places",
      p_operation: photoProviderOperation,
      p_reason: "catalog_photo_ingestion",
      p_place_id: null,
      p_area_key: `${place.id}:photo:${scopeHash.slice(0, 24)}`,
      p_window_start: new Date().toISOString(),
      p_requested_fields: ["photoUri", "media_bytes"],
    },
  );
  if (claimError) throw claimError;
  if (!claim?.allowed) return { status: "blocked" };
  const photoCallId = String(claim.call_id);
  let httpStatus: number | null = null;
  try {
    const mediaResponse = await fetch(
      `https://places.googleapis.com/v1/${photoName}/media?maxWidthPx=1200&skipHttpRedirect=true`,
      {
        headers: { "X-Goog-Api-Key": googleKey },
        signal: AbortSignal.timeout(providerFetchTimeoutMs),
      },
    );
    httpStatus = mediaResponse.status;
    if (!mediaResponse.ok) {
      throw new Error(`google_photo_http_${mediaResponse.status}`);
    }
    const mediaPayload = await mediaResponse.json().catch(() => ({}));
    const photoUri = String(mediaPayload?.photoUri || "").trim();
    if (!photoUri) throw new Error("google_photo_uri_missing");

    const photoResponse = await fetch(photoUri, {
      signal: AbortSignal.timeout(providerFetchTimeoutMs),
    });
    httpStatus = photoResponse.status;
    if (!photoResponse.ok) {
      throw new Error(`google_photo_download_http_${photoResponse.status}`);
    }
    const contentType = photoContentType(photoResponse);
    const bytes = await boundedPhotoBytes(photoResponse);
    const contentHash = await sha256(bytes);
    if (
      previousAsset?.content_hash &&
      previousAsset.content_hash !== contentHash && previousAsset.validated_at
    ) {
      throw new Error("google_photo_reviewed_bytes_changed");
    }

    const { data: duplicateAsset, error: duplicateError } = await db.from(
      "gremlin_place_media_assets",
    )
      .select("id,public_url,media_role,is_primary,storage_bucket,storage_path")
      .eq("place_id", place.id)
      .eq("content_hash", contentHash)
      .eq("validation_state", "valid")
      .neq("provider_photo_id", photoRecord.id)
      .limit(1)
      .maybeSingle();
    if (duplicateError) throw duplicateError;
    if (duplicateAsset && await verifiedStoredMediaUrl(db, duplicateAsset)) {
      const { error: finishError } = await db.rpc(
        "gremlin_finish_provider_call",
        {
          p_call_id: photoCallId,
          p_status: "success",
          p_http_status: httpStatus,
          p_duration_ms: Date.now() - callStartedAt,
          p_error_message: null,
        },
      );
      if (finishError) throw finishError;
      return { status: "duplicate" };
    }

    const isPrimary = !hasPrimary;
    const extension = contentType === "image/jpeg"
      ? "jpg"
      : contentType === "image/png"
      ? "png"
      : "webp";
    const storagePath = `${place.id}/${
      isPrimary ? "cover" : "gallery"
    }/${contentHash}.${extension}`;
    const { error: uploadError } = await db.storage.from(photoBucket).upload(
      storagePath,
      bytes,
      {
        contentType,
        upsert: false,
      },
    );
    if (uploadError) throw uploadError;
    const publicUrl =
      db.storage.from(photoBucket).getPublicUrl(storagePath).data.publicUrl;

    if (isPrimary) {
      const { error: clearPrimaryError } = await db.from(
        "gremlin_place_media_assets",
      )
        .update({ is_primary: false, updated_at: new Date().toISOString() })
        .eq("place_id", place.id)
        .eq("is_primary", true);
      if (clearPrimaryError) throw clearPrimaryError;
    }

    const now = new Date();
    const nextCheck = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000);
    const { data: asset, error: mediaError } = await db.from(
      "gremlin_place_media_assets",
    ).upsert({
      provider_photo_id: photoRecord.id,
      place_id: place.id,
      source: "google_places",
      media_role: "gallery",
      storage_bucket: photoBucket,
      storage_path: storagePath,
      public_url: publicUrl,
      width: photo.widthPx,
      height: photo.heightPx,
      mime_type: contentType,
      byte_size: bytes.byteLength,
      content_hash: contentHash,
      validation_state: "valid",
      validation_reason:
        "google_places_associates_photo_with_place;mime_signature_size_dimensions_valid",
      represents_place: true,
      is_logo: false,
      is_generic: false,
      is_street_view: false,
      is_inappropriate: false,
      is_primary: isPrimary,
      validated_at: now.toISOString(),
      next_check_at: nextCheck.toISOString(),
      updated_at: now.toISOString(),
    }, { onConflict: "provider_photo_id" }).select(
      "id,public_url,media_role,is_primary",
    ).single();
    if (mediaError) throw mediaError;

    const { error: placePhotoError } = await db.from("place_photos")
      .update({ storage_url: publicUrl })
      .eq("id", photoRecord.id);
    if (placePhotoError) throw placePhotoError;
    if (isPrimary) {
      const { error: coverError } = await db.from("places")
        .update({ cover_photo_url: publicUrl })
        .eq("place_id", place.id);
      if (coverError) throw coverError;
    }
    const { error: finishError } = await db.rpc(
      "gremlin_finish_provider_call",
      {
        p_call_id: photoCallId,
        p_status: "success",
        p_http_status: httpStatus,
        p_duration_ms: Date.now() - callStartedAt,
        p_error_message: null,
      },
    );
    if (finishError) throw finishError;
    return { status: "created", asset };
  } catch (error) {
    const message = errorMessage(error);
    const { error: finishError } = await db.rpc(
      "gremlin_finish_provider_call",
      {
        p_call_id: photoCallId,
        p_status: "error",
        p_http_status: httpStatus,
        p_duration_ms: Date.now() - callStartedAt,
        p_error_message: message,
      },
    );
    if (finishError) {
      console.error(
        "photo_provider_call_finish_failed",
        photoCallId,
        errorMessage(finishError),
      );
    }
    throw error;
  }
}

async function finalizePlacePhotos(
  db: any,
  places: any[],
  googleKey: string,
) {
  const results: {
    created: number;
    existing: number;
    unavailable: number;
    failed: number;
    blocked: number;
    duplicate: number;
    rejected: number;
    places_processed: number;
    places_with_media: number;
    candidates_considered: number;
    assets: MediaAsset[];
  } = {
    created: 0,
    existing: 0,
    unavailable: 0,
    failed: 0,
    blocked: 0,
    duplicate: 0,
    rejected: 0,
    places_processed: 0,
    places_with_media: 0,
    candidates_considered: 0,
    assets: [],
  };
  const boundedPlaces = places.slice(0, maxMediaPlaces);
  let nextIndex = 0;
  const workers = Array.from({
    length: Math.min(mediaConcurrency, boundedPlaces.length),
  }, async () => {
    while (nextIndex < boundedPlaces.length) {
      const place = boundedPlaces[nextIndex++];
      results.places_processed += 1;
      const candidates = [
        ...new Map(
          (Array.isArray(place?.photos) ? place.photos : [])
            .filter((candidate: any) => {
              const width = Number(candidate?.widthPx || 0);
              const height = Number(candidate?.heightPx || 0);
              return String(candidate?.name || "").trim() &&
                Math.min(width, height) >= 400 &&
                Math.max(width, height) >= 600;
            })
            .map((
              candidate: any,
            ) => [String(candidate.name).trim(), candidate]),
        ).values(),
      ]
        .slice(0, maxPhotoCandidatesPerPlace);
      if (!candidates.length) {
        results.unavailable += 1;
        continue;
      }
      let usefulPhotos = 0;
      let hasPrimary = false;
      for (const candidate of candidates) {
        if (usefulPhotos >= maxPhotosPerPlace) break;
        results.candidates_considered += 1;
        try {
          const outcome = await ingestGooglePhoto(
            db,
            place,
            candidate,
            googleKey,
            hasPrimary,
          );
          results[outcome.status] += 1;
          if (outcome.asset) {
            usefulPhotos += 1;
            hasPrimary ||= outcome.asset.is_primary;
            results.assets.push(outcome.asset);
          }
        } catch (error) {
          results.failed += 1;
          console.error(
            "place_photo_ingestion_failed",
            place?.id,
            errorMessage(error),
          );
        }
      }
      if (usefulPhotos) results.places_with_media += 1;
      else results.unavailable += 1;
    }
  });
  await Promise.all(workers);
  return results;
}

async function persistPlace(db: any, place: any, areaKey: string) {
  if (!place?.id) return;
  const location = place.location || {};
  const row = {
    place_id: place.id,
    name: String(place.displayName?.text || "").trim() || "Nome indisponível",
    business_status: place.businessStatus ?? null,
    latitude: location.latitude ?? null,
    longitude: location.longitude ?? null,
    rating: place.rating ?? null,
    user_ratings_total: place.userRatingCount ?? null,
    vicinity: place.shortFormattedAddress ?? null,
    formatted_address: place.formattedAddress ?? null,
    short_formatted_address: place.shortFormattedAddress ?? null,
    primary_type: place.primaryType ?? null,
    primary_type_display_name: place.primaryTypeDisplayName?.text ?? null,
    types: place.types || [],
    google_maps_uri: place.googleMapsUri ?? null,
    website_uri: place.websiteUri ?? null,
    price_level: place.priceLevel ?? null,
    utc_offset_minutes: place.utcOffsetMinutes ?? null,
    regular_opening_hours: place.regularOpeningHours ?? null,
    current_opening_hours: place.currentOpeningHours ?? null,
    source_area_key: areaKey,
    google_data_fetched_at: new Date().toISOString(),
    updated_at: new Date().toISOString(),
  };
  const { error: placeError } = await db.from("places").upsert(row, {
    onConflict: "place_id",
  });
  if (placeError) throw placeError;

  const { error: linkError } = await db.from("area_place_links").upsert(
    { area_key: areaKey, place_id: place.id },
    { onConflict: "area_key,place_id" },
  );
  if (linkError) throw linkError;

  const types = [
    ...new Set(
      (Array.isArray(place.types) ? place.types : [])
        .map((type: unknown) => String(type).trim()).filter(Boolean),
    ),
  ];
  if (types.length) {
    const { error: typeError } = await db.from("place_types").upsert(
      types.map((type) => ({ place_id: place.id, type })),
      { onConflict: "place_id,type", ignoreDuplicates: true },
    );
    if (typeError) throw typeError;
  }

  const photos = Array.isArray(place.photos) ? place.photos : [];
  const photoRows = photos.flatMap((photo: any, sort: number) => {
    const photoName = String(photo?.name || "").trim();
    if (!photoName) return [];
    return [{
      place_id: place.id,
      photo_reference: photoName,
      photo_name: photoName,
      height: photo.heightPx ?? null,
      width: photo.widthPx ?? null,
      html_attributions: photo.authorAttributions || [],
      author_attributions: photo.authorAttributions || [],
      google_maps_uri: photo.googleMapsUri ?? null,
      flag_content_uri: photo.flagContentUri ?? null,
      sort_order: sort,
    }];
  });
  if (photoRows.length) {
    const { error: photoError } = await db.from("place_photos").upsert(
      photoRows,
      {
        onConflict: "photo_name",
      },
    );
    if (photoError) throw photoError;
  }
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  let callId: string | null = null;
  let db: any = null;
  let areaKey: string | null = null;
  const startedAt = Date.now();
  try {
    requireServiceRole(req);
    if (req.method !== "POST") {
      return json({ error: "method_not_allowed" }, 405);
    }
    const body = await req.json();
    const latitude = Number(body.latitude), longitude = Number(body.longitude);
    const reason = String(body.reason || "city_demand_discovery").trim();
    if (
      !new Set([
        "city_demand_discovery",
        "scheduled_catalog_refresh",
        "manual_admin_retry",
      ]).has(reason)
    ) {
      return json({ error: "invalid_reason" }, 400);
    }
    if (
      !Number.isFinite(latitude) || !Number.isFinite(longitude) ||
      latitude < -85 || latitude > 85 || longitude < -180 || longitude > 180
    ) {
      return json({ error: "invalid_location" }, 400);
    }

    db = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
      { auth: { persistSession: false } },
    );
    const cell = cellFor(latitude, longitude);
    areaKey = cell.key;
    const { data: areaClaimed, error: areaClaimError } = await db.rpc(
      "claim_area_mapping",
      {
        p_area_key: cell.key,
        p_center_lat: cell.lat,
        p_center_lng: cell.lng,
        p_radius_m: radius,
      },
    );
    if (areaClaimError) throw areaClaimError;
    if (!areaClaimed && reason !== "manual_admin_retry") {
      const { data: area } = await db.from("area_cache").select(
        "status,places_count,mapped_at",
      )
        .eq("area_key", cell.key).maybeSingle();
      return json({
        area_key: cell.key,
        places_saved: area?.places_count || 0,
        google_search_executed: false,
        status: area?.status || "mapping",
      }, area?.status === "mapped" ? 200 : 202);
    }

    const key = await edgeSecret(db, "GOOGLE_PLACES_API_KEY");
    const placeIds = new Set<string>();
    const discoveredPlaces = new Map<string, any>();
    const groupResults: Array<Record<string, unknown>> = [];
    let executedGroups = 0;
    for (const group of discoveryGroups) {
      const groupStartedAt = Date.now();
      const operation = reason === "manual_admin_retry"
        ? "nearby_discovery_retry"
        : "nearby_discovery";
      const providerAreaKey = `${cell.key}:${group.key}`;
      let groupCallId: string | null = null;
      let groupHttpStatus: number | null = null;
      try {
        const { data: providerClaim, error: providerClaimError } = await db.rpc(
          "gremlin_claim_provider_call",
          {
            p_provider: "google_places",
            p_operation: operation,
            p_reason: `${reason}_${group.key}`,
            p_place_id: null,
            p_area_key: providerAreaKey,
            p_window_start: new Date().toISOString(),
            p_requested_fields: googleFields,
          },
        );
        if (providerClaimError) throw providerClaimError;
        if (!providerClaim?.allowed) {
          groupResults.push({
            group: group.key,
            executed: false,
            reason: providerClaim?.reason || "provider_call_blocked",
          });
          if (providerClaim?.reason === "daily_limit_reached") break;
          continue;
        }
        groupCallId = String(providerClaim.call_id);
        callId = groupCallId;
        const response = await fetch(
          "https://places.googleapis.com/v1/places:searchNearby",
          {
            method: "POST",
            headers: {
              "Content-Type": "application/json",
              "X-Goog-Api-Key": key,
              "X-Goog-FieldMask": googleFields.map((field) => `places.${field}`)
                .join(","),
            },
            body: JSON.stringify({
              languageCode: "pt-BR",
              includedTypes: group.types,
              excludedTypes: [
                "convenience_store",
                "gas_station",
                "grocery_store",
                "supermarket",
                "wholesaler",
              ],
              maxResultCount: 20,
              rankPreference: "POPULARITY",
              locationRestriction: {
                circle: {
                  center: { latitude: cell.lat, longitude: cell.lng },
                  radius,
                },
              },
            }),
            signal: AbortSignal.timeout(providerFetchTimeoutMs),
          },
        );
        groupHttpStatus = response.status;
        const payload = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(`google_http_${response.status}`);

        const places = Array.isArray(payload.places) ? payload.places : [];
        let placesSaved = 0;
        let placesFailed = 0;
        for (const place of places) {
          try {
            await persistPlace(db, place, cell.key);
            if (place?.id) {
              placeIds.add(String(place.id));
              discoveredPlaces.set(String(place.id), place);
              placesSaved += 1;
            }
          } catch (error) {
            placesFailed += 1;
            console.error(
              "place_persistence_failed",
              place?.id,
              errorMessage(error),
            );
          }
        }
        const { error: finishError } = await db.rpc(
          "gremlin_finish_provider_call",
          {
            p_call_id: groupCallId,
            p_status: places.length ? "success" : "empty",
            p_http_status: response.status,
            p_duration_ms: Date.now() - groupStartedAt,
            p_error_message: null,
          },
        );
        if (finishError) throw finishError;
        groupCallId = null;
        callId = null;
        executedGroups += 1;
        groupResults.push({
          group: group.key,
          executed: true,
          status: response.status,
          places: places.length,
          places_saved: placesSaved,
          places_failed: placesFailed,
        });
      } catch (error) {
        const message = errorMessage(error);
        if (groupCallId) {
          const { error: finishError } = await db.rpc(
            "gremlin_finish_provider_call",
            {
              p_call_id: groupCallId,
              p_status: "error",
              p_http_status: groupHttpStatus,
              p_duration_ms: Date.now() - groupStartedAt,
              p_error_message: message,
            },
          );
          if (finishError) {
            console.error(
              "discovery_provider_call_finish_failed",
              groupCallId,
              errorMessage(finishError),
            );
          }
          groupCallId = null;
          callId = null;
        }
        groupResults.push({
          group: group.key,
          executed: groupHttpStatus !== null,
          status: groupHttpStatus,
          places: 0,
          error: message,
        });
        console.error("discovery_group_failed", group.key, message);
      }
    }
    if (!executedGroups && !placeIds.size) {
      await db.rpc("fail_area_mapping", {
        p_area_key: cell.key,
        p_error: String(
          groupResults[0]?.reason || groupResults[0]?.error ||
            "provider_call_blocked",
        ),
      });
      return json(
        {
          area_key: cell.key,
          google_search_executed: false,
          status: "deferred",
          groups: groupResults,
        },
        groupResults.some((item) => item.reason === "daily_limit_reached")
          ? 429
          : 202,
      );
    }
    const media = await finalizePlacePhotos(
      db,
      [...discoveredPlaces.values()],
      key,
    );
    const { error: approvalError } = await db.rpc(
      "gremlin_refresh_catalog_approval",
    );
    if (approvalError) throw approvalError;
    const { error: completeError } = await db.rpc("complete_area_mapping", {
      p_area_key: cell.key,
      p_places_count: placeIds.size,
    });
    if (completeError) throw completeError;
    return json({
      area_key: cell.key,
      places_saved: placeIds.size,
      google_search_executed: executedGroups > 0,
      media,
      groups: groupResults,
      status: "mapped",
    });
  } catch (error) {
    const message = errorMessage(error);
    if (db && callId) {
      await db.rpc("gremlin_finish_provider_call", {
        p_call_id: callId,
        p_status: "error",
        p_http_status: null,
        p_duration_ms: Date.now() - startedAt,
        p_error_message: message,
      });
    }
    if (db && areaKey) {
      await db.rpc("fail_area_mapping", {
        p_area_key: areaKey,
        p_error: message,
      });
    }
    return json(
      { error: message },
      message === "service_role_required" ? 401 : 500,
    );
  }
});
