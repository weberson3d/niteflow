import { assertEquals, assertGreater } from "jsr:@std/assert@1";
import { canonicalCategory, canonicalPlaceCategory, categoryFilterMatches, diversifyRecommendations, inferCategoryAffinities, placeCategoryMetadata } from "./recommendation.ts";

Deno.test("canonicaliza categorias e aliases em português", () => {
  assertEquals(canonicalCategory("Bares"), "bars");
  assertEquals(canonicalCategory("night_club", "Baladas"), "nightlife");
  assertEquals(canonicalCategory("Pontos turísticos"), "attractions");
  assertEquals(canonicalCategory("Cafetería"), "cafes");
  assertEquals(canonicalCategory("nightlife"), "nightlife");
  assertEquals(canonicalCategory("culture"), "culture");
  assertEquals(canonicalCategory("attractions"), "attractions");
  assertEquals(canonicalCategory("cervej"), "bars");
  assertEquals(canonicalCategory("hamburguer"), "restaurants");
  assertEquals(canonicalCategory("amusement"), "attractions");
});

Deno.test("prioriza tipo principal sobre tipos auxiliares", () => {
  assertEquals(canonicalPlaceCategory("cafe", "Cafeteria", ["restaurant", "food"]), "cafes");
  assertEquals(canonicalPlaceCategory("night_club", "Casa noturna", ["bar"]), "nightlife");
});

Deno.test("cobre aliases de produto em português e tipos dos provedores", () => {
  const cases = [
    ["boate", "nightlife"], ["casa_noturna", "nightlife"], ["balada", "nightlife"],
    ["sushi_restaurant", "restaurants"], ["doceria", "cafes"], ["dessert_shop", "cafes"],
    ["sorveteria", "cafes"], ["ice_cream_shop", "cafes"], ["praça", "parks"], ["plaza", "parks"],
    ["movie_theater", "attractions"], ["cinema", "attractions"], ["museu", "culture"],
    ["shopping_mall", "attractions"], ["festival", "events"],
  ];
  for (const [input, expected] of cases) assertEquals(canonicalCategory(input), expected, input);
});

Deno.test("retorna chave, grupo e rótulo específico sem quebrar as chaves existentes", () => {
  assertEquals(placeCategoryMetadata("sushi_restaurant", "Restaurante", ["food"]), {
    category_key: "restaurants", category_group: "gastronomy", category_label: "Sushi", subcategory_key: "japanese",
  });
  assertEquals(placeCategoryMetadata("dessert_shop", "Doces da Vila", ["food"]), {
    category_key: "cafes", category_group: "gastronomy", category_label: "Doceria", subcategory_key: "desserts",
  });
  assertEquals(placeCategoryMetadata("ice_cream_shop", "Gelato", ["dessert_shop", "food"]), {
    category_key: "cafes", category_group: "gastronomy", category_label: "Sorveteria", subcategory_key: "ice_cream",
  });
  assertEquals(placeCategoryMetadata("plaza", "Praça Central", []), {
    category_key: "parks", category_group: "leisure_culture", category_label: "Praça",
  });
  assertEquals(placeCategoryMetadata("movie_theater", "Cinema Central", []), {
    category_key: "attractions", category_group: "leisure_culture", category_label: "Cinema", subcategory_key: "cinemas",
  });
  assertEquals(placeCategoryMetadata("museum", "Museu Histórico", []), {
    category_key: "culture", category_group: "leisure_culture", category_label: "Museu",
  });
  assertEquals(placeCategoryMetadata("shopping_mall", "Shopping Central", []), {
    category_key: "attractions", category_group: "leisure_culture", category_label: "Shopping",
  });
  assertEquals(placeCategoryMetadata("night_club", "Boate Azul", ["bar"]), {
    category_key: "nightlife", category_group: "nightlife_group", category_label: "Boate",
  });
});

Deno.test("filtro usa folhas, aliases, grupos e arrays com semântica OR", () => {
  assertEquals(categoryFilterMatches("restaurants", "sushi_restaurant"), true);
  assertEquals(categoryFilterMatches("sushi", "restaurants", "sushi restaurant"), true);
  assertEquals(categoryFilterMatches("japanese", "restaurants", "sushi restaurant"), true);
  assertEquals(categoryFilterMatches("japanese", "restaurants", "pizza restaurant"), false);
  assertEquals(categoryFilterMatches("cinemas", "attractions", "movie theater"), true);
  assertEquals(categoryFilterMatches("cinemas", "attractions", "shopping mall"), false);
  assertEquals(categoryFilterMatches("gastronomy", "dessert_shop"), true);
  assertEquals(categoryFilterMatches("nightlife_group", "night_club"), true);
  assertEquals(categoryFilterMatches("leisure_culture", "museum"), true);
  assertEquals(categoryFilterMatches(["bars", "parks"], "plaza"), true);
  assertEquals(categoryFilterMatches(["bars", "restaurants"], "museum"), false);
  assertEquals(categoryFilterMatches([], "museum"), true);
});

Deno.test("aprende afinidade de outros lugares da mesma categoria", () => {
  const now = Date.parse("2026-08-08T12:00:00Z");
  const categories = new Map([["visited", "bars"], ["ignored", "parks"]]);
  const affinities = inferCategoryAffinities([
    { place_id: "visited", signal_type: "visit_confirmed", created_at: "2026-08-07T12:00:00Z" },
    { place_id: "visited", signal_type: "route_opened", created_at: "2026-08-07T12:00:00Z" },
  ], categories, [], now);
  assertGreater(affinities.get("bars") || 0, .5);
  assertEquals(affinities.has("parks"), false);
});

Deno.test("aprende categoria pesquisada sem criar afinidade genérica", () => {
  const affinities = inferCategoryAffinities([{ signal_type: "search", reason: "bares" }], new Map(), []);
  assertGreater(affinities.get("bars") || 0, 0);
  assertEquals(affinities.has("other"), false);
});

Deno.test("motivo de distância não cria aversão à categoria", () => {
  const categories = new Map([["place", "restaurants"]]);
  const distance = inferCategoryAffinities([{ place_id: "place", signal_type: "disliked", reason: "Muito longe" }], categories, []);
  const category = inferCategoryAffinities([{ place_id: "place", signal_type: "disliked", reason: "Não gosto dessa categoria" }], categories, []);
  assertGreater(distance.get("restaurants") || 0, category.get("restaurants") || 0);
});

Deno.test("diversifica sem perder primeiro lugar ou candidatos", () => {
  const input = [
    { id: "a", category: "bars", score: 100 },
    { id: "b", category: "bars", score: 99 },
    { id: "c", category: "bars", score: 98 },
    { id: "d", category: "parks", score: 96 },
    { id: "e", category: "culture", score: 95 },
  ];
  const output = diversifyRecommendations(input, (item) => item.category, (item) => item.score);
  assertEquals(output[0].id, "a");
  assertEquals(output[2].id, "d");
  assertEquals(new Set(output.map((item) => item.id)), new Set(input.map((item) => item.id)));
});
