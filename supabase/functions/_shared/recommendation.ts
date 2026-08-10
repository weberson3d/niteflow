export type BehaviorSignal = {
  place_id?: string | null;
  signal_type?: string | null;
  reason?: string | null;
  dwell_ms?: number | null;
  created_at?: string | null;
};

export type CategoryKey = "bars" | "nightlife" | "restaurants" | "cafes" | "parks" | "culture" | "attractions" | "events" | "other";
export type CategoryGroup = "gastronomy" | "nightlife_group" | "leisure_culture" | "other";
export type CategoryMetadata = {
  category_key: CategoryKey;
  category_group: CategoryGroup;
  category_label: string;
  subcategory_key?: string;
};

type CategoryDefinition = {
  group: Exclude<CategoryGroup, "other">;
  label: string;
  aliases: readonly string[];
  labels: readonly { key?: string; label: string; aliases: readonly string[] }[];
};

// The keys are part of the API contract. Add provider aliases and labels here rather than at call sites.
export const RECOMMENDATION_TAXONOMY: Record<Exclude<CategoryKey, "other">, CategoryDefinition> = {
  bars: {
    group: "nightlife_group",
    label: "Bar",
    aliases: ["bars", "bar", "bares", "barzinho", "barzinhos", "boteco", "botecos", "pub", "beer", "beer garden", "cervej", "cerveja", "cervejaria", "wine", "wine bar", "vinho", "bar de vinhos", "karaoke"],
    labels: [
      { label: "Karaokê", aliases: ["karaoke", "karaoke bar"] },
      { label: "Cervejaria", aliases: ["cervejaria", "brewery", "beer garden"] },
      { label: "Bar de vinhos", aliases: ["wine bar", "bar de vinhos"] },
      { label: "Pub", aliases: ["pub"] },
    ],
  },
  nightlife: {
    group: "nightlife_group",
    label: "Vida noturna",
    aliases: ["nightlife", "night club", "nightclub", "night club venue", "boate", "boates", "casa noturna", "casas noturnas", "balada", "baladas", "dance hall", "danceteria", "discoteca", "music venue"],
    labels: [
      { label: "Boate", aliases: ["night club", "nightclub", "boate", "boates", "danceteria", "discoteca"] },
      { label: "Casa noturna", aliases: ["casa noturna", "casas noturnas", "balada", "baladas", "dance hall"] },
      { label: "Casa de shows", aliases: ["music venue"] },
    ],
  },
  restaurants: {
    group: "gastronomy",
    label: "Restaurante",
    aliases: ["restaurants", "restaurant", "restaurante", "restaurantes", "food", "food court", "comida", "sushi", "sushi restaurant", "japanese restaurant", "churrascaria", "steakhouse", "pizzaria", "pizza restaurant", "hamburguer", "hamburgueria", "hamburger restaurant", "fast food restaurant"],
    labels: [
      { key: "japanese", label: "Sushi", aliases: ["sushi", "sushi restaurant"] },
      { key: "japanese", label: "Restaurante japonês", aliases: ["japanese restaurant"] },
      { label: "Churrascaria", aliases: ["churrascaria", "steakhouse"] },
      { label: "Pizzaria", aliases: ["pizzaria", "pizza restaurant"] },
      { label: "Hamburgueria", aliases: ["hamburgueria", "hamburger restaurant"] },
      { label: "Praça de alimentação", aliases: ["food court"] },
    ],
  },
  cafes: {
    group: "gastronomy",
    label: "Café",
    aliases: ["cafes", "cafe", "cafeteria", "coffee", "coffee shop", "bakery", "padaria", "confeitaria", "doceria", "dessert", "dessert shop", "sorveteria", "ice cream", "ice cream shop", "gelateria"],
    labels: [
      { key: "desserts", label: "Doceria", aliases: ["doceria", "dessert", "dessert shop", "confeitaria"] },
      { key: "ice_cream", label: "Sorveteria", aliases: ["sorveteria", "ice cream", "ice cream shop", "gelateria"] },
      { label: "Padaria", aliases: ["bakery", "padaria"] },
      { label: "Cafeteria", aliases: ["cafeteria", "coffee", "coffee shop"] },
    ],
  },
  parks: {
    group: "leisure_culture",
    label: "Parque",
    aliases: ["parks", "park", "parque", "parques", "garden", "jardim", "praca", "pracas", "plaza", "public square", "city park", "national park"],
    labels: [
      { label: "Praça", aliases: ["praca", "pracas", "plaza", "public square"] },
      { label: "Jardim", aliases: ["garden", "jardim"] },
    ],
  },
  culture: {
    group: "leisure_culture",
    label: "Cultura",
    aliases: ["culture", "cultural", "cultural center", "centro cultural", "museum", "museums", "museu", "museus", "art gallery", "galeria de arte", "philharmonic", "teatro", "theater", "performing arts theater", "library", "biblioteca"],
    labels: [
      { label: "Museu", aliases: ["museum", "museums", "museu", "museus"] },
      { label: "Teatro", aliases: ["teatro", "theater", "performing arts theater"] },
      { label: "Galeria de arte", aliases: ["art gallery", "galeria de arte"] },
      { label: "Centro cultural", aliases: ["cultural center", "centro cultural"] },
      { label: "Biblioteca", aliases: ["library", "biblioteca"] },
    ],
  },
  attractions: {
    group: "leisure_culture",
    label: "Atração",
    aliases: ["attractions", "attraction", "tourist", "tourist attraction", "tourism", "landmark", "atracao", "atracoes", "ponto turistico", "pontos turist", "pontos turisticos", "cinema", "movie theater", "movie theatre", "shopping", "shopping mall", "mall", "amusement", "amusement park", "theme park", "zoo", "aquarium", "bowling alley"],
    labels: [
      { key: "cinemas", label: "Cinema", aliases: ["cinema", "cinemas", "movie theater", "movie theatre"] },
      { label: "Shopping", aliases: ["shopping", "shopping mall", "mall"] },
      { label: "Parque de diversões", aliases: ["amusement park", "theme park"] },
      { label: "Zoológico", aliases: ["zoo"] },
      { label: "Aquário", aliases: ["aquarium"] },
      { label: "Boliche", aliases: ["bowling alley"] },
      { label: "Ponto turístico", aliases: ["tourist", "tourist attraction", "landmark", "ponto turistico", "pontos turisticos"] },
    ],
  },
  events: {
    group: "leisure_culture",
    label: "Evento",
    aliases: ["events", "event", "evento", "eventos", "event venue", "convention", "convention center", "concert", "concert hall", "show", "stadium", "estadio", "festival", "festivais"],
    labels: [
      { label: "Festival", aliases: ["festival", "festivais"] },
      { label: "Show", aliases: ["concert", "concert hall", "show"] },
      { label: "Centro de convenções", aliases: ["convention", "convention center"] },
      { label: "Estádio", aliases: ["stadium", "estadio"] },
    ],
  },
};

export const PRODUCT_CATEGORY_GROUPS: Record<Exclude<CategoryGroup, "other">, readonly Exclude<CategoryKey, "other">[]> = {
  gastronomy: ["restaurants", "cafes"],
  nightlife_group: ["bars", "nightlife"],
  leisure_culture: ["parks", "culture", "attractions", "events"],
};

export function normalizeRecommendationText(value: unknown): string {
  return String(value || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase()
    .replace(/[^a-z0-9]+/g, " ").trim().replace(/\s+/g, " ");
}

function aliasMatches(haystack: string, alias: string): boolean {
  const normalizedAlias = normalizeRecommendationText(alias);
  return normalizedAlias.length > 0 && ` ${haystack} `.includes(` ${normalizedAlias} `);
}

export function canonicalCategory(...values: unknown[]): CategoryKey {
  const haystack = normalizeRecommendationText(values.flatMap((value) => Array.isArray(value) ? value : [value]).join(" "));
  const direct = haystack.trim().replace(/\s+/g, "_");
  if (direct in RECOMMENDATION_TAXONOMY) return direct as CategoryKey;
  let bestMatch: { category: CategoryKey; length: number } | null = null;
  for (const [category, definition] of Object.entries(RECOMMENDATION_TAXONOMY)) {
    for (const alias of definition.aliases) {
      const normalizedAlias = normalizeRecommendationText(alias);
      if (aliasMatches(haystack, normalizedAlias) && (!bestMatch || normalizedAlias.length > bestMatch.length)) {
        bestMatch = { category: category as CategoryKey, length: normalizedAlias.length };
      }
    }
  }
  return bestMatch?.category || "other";
}

export function canonicalPlaceCategory(primaryType: unknown, displayName: unknown, types: unknown, tags?: unknown): CategoryKey {
  for (const value of [primaryType, displayName, types, tags]) {
    const category = canonicalCategory(value);
    if (category !== "other") return category;
  }
  return "other";
}

export function placeCategoryMetadata(primaryType: unknown, displayName: unknown, types: unknown, tags?: unknown): CategoryMetadata {
  const categoryKey = canonicalPlaceCategory(primaryType, displayName, types, tags) as CategoryKey;
  if (categoryKey === "other") return { category_key: "other", category_group: "other", category_label: "Outro" };
  const definition = RECOMMENDATION_TAXONOMY[categoryKey];
  let specific: CategoryDefinition["labels"][number] | undefined;
  for (const value of [primaryType, displayName, types, tags]) {
    const haystack = normalizeRecommendationText(Array.isArray(value) ? value.join(" ") : value);
    specific = definition.labels
      .map((candidate) => ({
        candidate,
        length: Math.max(0, ...candidate.aliases.filter((alias) => aliasMatches(haystack, alias)).map((alias) => normalizeRecommendationText(alias).length)),
      }))
      .sort((left, right) => right.length - left.length)
      .find((match) => match.length > 0)?.candidate;
    if (specific) break;
  }
  return {
    category_key: categoryKey,
    category_group: definition.group,
    category_label: specific?.label || definition.label,
    ...(specific?.key ? { subcategory_key: specific.key } : {}),
  };
}

export function categoryFilterMatches(filter: unknown, ...categoryValues: unknown[]): boolean {
  const selected = (Array.isArray(filter) ? filter : [filter])
    .flatMap((value) => Array.isArray(value) ? value : [value])
    .map(normalizeRecommendationText).filter(Boolean);
  if (!selected.length) return true;

  const metadata = placeCategoryMetadata(categoryValues[0], categoryValues[1], categoryValues[2], categoryValues[3]);
  const categoryKey = metadata.category_key;
  const categoryGroup = metadata.category_group;
  const haystack = normalizeRecommendationText(categoryValues.flatMap((value) => Array.isArray(value) ? value : [value]).join(" "));
  return selected.some((value) => {
    const groupKey = value.replace(/\s+/g, "_") as CategoryGroup;
    if (groupKey in PRODUCT_CATEGORY_GROUPS) return categoryGroup === groupKey;
    if (metadata.subcategory_key === groupKey) return true;
    const selectedCategory = canonicalCategory(value);
    if (selectedCategory !== "other") return categoryKey === selectedCategory;
    return aliasMatches(haystack, value);
  });
}

function signalWeight(signal: BehaviorSignal): number {
  switch (signal.signal_type) {
    case "visit_confirmed": return 6;
    case "reviewed": return 6;
    case "posted": return 5;
    case "route_opened": return 3;
    case "accepted": return 3;
    case "dwell": return Number(signal.dwell_ms || 0) >= 30_000 ? 2 : 0;
    case "view": return .5;
    case "search": return .75;
    case "filter": return 1.25;
    case "dismissed": return -1;
    case "disliked": return normalizeRecommendationText(signal.reason).includes("nao gosto dessa categoria") ? -6 : -.5;
    default: return 0;
  }
}

export function inferCategoryAffinities(
  signals: BehaviorSignal[],
  categoryByPlace: Map<string, string>,
  favoritePlaceIds: Iterable<string>,
  now = Date.now(),
): Map<string, number> {
  const scores = new Map<string, number>();
  for (const signal of signals) {
    const placeId = String(signal.place_id || "");
    const category = categoryByPlace.get(placeId) || (["search", "filter"].includes(String(signal.signal_type)) ? canonicalCategory(signal.reason) : null);
    if (!category || category === "other") continue;
    const rawWeight = signalWeight(signal);
    if (!rawWeight) continue;
    const createdAt = Date.parse(String(signal.created_at || ""));
    const ageDays = Number.isFinite(createdAt) ? Math.max(0, (now - createdAt) / 86_400_000) : 45;
    const decay = Math.max(.2, 1 - ageDays / 56);
    scores.set(category, (scores.get(category) || 0) + rawWeight * decay);
  }
  for (const placeId of favoritePlaceIds) {
    const category = categoryByPlace.get(placeId);
    if (category && category !== "other") scores.set(category, (scores.get(category) || 0) + 6);
  }
  return new Map([...scores].map(([category, score]) => [category, Math.tanh(score / 10)]));
}

export function diversifyRecommendations<T>(
  items: T[],
  categoryOf: (item: T) => string,
  scoreOf: (item: T) => number,
  diversifiedPositions = 24,
  scoreTolerance = 8,
): T[] {
  if (items.length < 3) return [...items];
  const remaining = [...items];
  const result: T[] = [remaining.shift()!];
  while (remaining.length && result.length < diversifiedPositions) {
    const topScore = scoreOf(remaining[0]);
    const lastCategory = categoryOf(result[result.length - 1]);
    const previousCategory = result.length > 1 ? categoryOf(result[result.length - 2]) : "";
    let selectedIndex = 0;
    if (lastCategory !== "other" && lastCategory === previousCategory) {
      const alternative = remaining.findIndex((item) =>
        categoryOf(item) !== lastCategory && categoryOf(item) !== "other" && topScore - scoreOf(item) <= scoreTolerance
      );
      if (alternative >= 0) selectedIndex = alternative;
    }
    result.push(remaining.splice(selectedIndex, 1)[0]);
  }
  return [...result, ...remaining];
}
