package com.niteflow.app

import java.text.Normalizer

internal data class GremlinCategoryLeaf(
    val key: String,
    val label: String,
    val aliases: Set<String>
)

internal data class GremlinCategoryGroup(
    val key: String,
    val label: String,
    val leaves: List<GremlinCategoryLeaf>,
    val aliases: Set<String> = emptySet()
)

internal data class GremlinResolvedCategory(
    val key: String,
    val groupKey: String,
    val label: String
)

internal object GremlinCategories {
    val groups = listOf(
        GremlinCategoryGroup(
            key = "gastronomy",
            label = "Gastronomia",
            aliases = setOf("gastronomy", "gastronomia", "food", "comida"),
            leaves = listOf(
                leaf("japanese", "Sushi e japonesa", "japanese", "japonesa", "japones", "sushi", "sushi restaurant"),
                leaf("cafes", "Cafeterias", "cafe", "cafes", "cafeteria", "coffee", "coffee shop"),
                leaf("desserts", "Docerias", "dessert", "desserts", "doceria", "doces", "confeitaria", "cake shop"),
                leaf("ice_cream", "Sorveterias", "ice cream", "ice cream shop", "sorvete", "sorveteria", "gelateria"),
                leaf("restaurants", "Restaurantes", "restaurant", "restaurante", "pizzaria", "hamburgueria", "lanchonete", "food court", "praca de alimentacao")
            )
        ),
        GremlinCategoryGroup(
            key = "nightlife",
            label = "Bares e vida noturna",
            aliases = setOf("nightlife", "vida noturna", "bares e vida noturna"),
            leaves = listOf(
                leaf("bars", "Bares", "bar", "bars", "pub", "cocktail bar", "wine bar", "bar and grill", "bar e grill"),
                leaf("nightlife", "Baladas e boates", "nightlife", "night club", "nightclub", "balada", "baladas", "boate", "boates", "casa noturna", "dance club")
            )
        ),
        GremlinCategoryGroup(
            key = "leisure",
            label = "Lazer e cultura",
            aliases = setOf("leisure", "lazer", "culture and leisure", "lazer e cultura"),
            leaves = listOf(
                leaf("parks", "Parques e praças", "park", "parks", "parque", "parques", "plaza", "praca", "pracas", "public square"),
                leaf("cinemas", "Cinemas", "cinema", "cinemas", "movie theater", "movie theatre"),
                leaf("culture", "Museus e cultura", "culture", "cultura", "museum", "museu", "cultural center", "centro cultural", "art gallery", "galeria de arte", "theater", "teatro", "concert hall", "casa de shows"),
                leaf("attractions", "Shoppings e atrações", "attraction", "attractions", "atracao", "atracoes", "tourist attraction", "shopping", "shopping mall", "amusement", "bowling", "boliche", "zoo", "aquarium", "aquario", "observation deck", "mirante"),
                leaf("events", "Eventos", "event", "events", "evento", "eventos", "event venue", "espaco de eventos")
            )
        )
    )

    private val leaves = groups.flatMap { group -> group.leaves.map { group to it } }

    fun resolve(key: String?, group: String?, label: String?): GremlinResolvedCategory {
        val normalizedKey = normalize(key)
        val normalizedLabel = normalize(label)
        val leafMatch = leaves.firstOrNull { (_, leaf) -> matches(normalizedLabel, leaf.aliases) }
            ?: leaves.firstOrNull { (_, leaf) -> matches(normalizedKey, leaf.aliases + leaf.key) }
        val groupMatch = leafMatch?.first ?: groups.firstOrNull { candidate ->
            matches(normalize(group), candidate.aliases + candidate.key + candidate.label)
        }
        if (leafMatch == null && groupMatch == null) {
            return GremlinResolvedCategory("other", "", label?.trim().takeUnless(String?::isNullOrBlank) ?: "Outro")
        }
        requireNotNull(groupMatch)
        val fallbackKey = when (groupMatch.key) {
            "gastronomy" -> "restaurants"
            "nightlife" -> "bars"
            else -> "attractions"
        }
        val resolvedLeaf = leafMatch?.second ?: groupMatch.leaves.first { it.key == fallbackKey }
        val displayLabel = label?.trim().takeUnless { it.isNullOrBlank() || normalize(it) in resolvedLeaf.aliases || normalize(it) == resolvedLeaf.key }
            ?: resolvedLeaf.label
        return GremlinResolvedCategory(resolvedLeaf.key, groupMatch.key, displayLabel)
    }

    fun group(key: String?): GremlinCategoryGroup? = groups.firstOrNull { it.key == key }

    fun leaf(key: String?): GremlinCategoryLeaf? = leaves.firstOrNull { it.second.key == key }?.second

    fun groupForLeaf(key: String?): GremlinCategoryGroup? = leaves.firstOrNull { it.second.key == key }?.first

    fun matches(place: GremlinPlace, groupKey: String?, leafKey: String? = null): Boolean =
        if (leafKey != null) place.categoryKey == leafKey else groupKey == null || place.categoryGroup == groupKey

    private fun leaf(key: String, label: String, vararg aliases: String) =
        GremlinCategoryLeaf(key, label, aliases.map(::normalize).toSet() + key)

    private fun matches(value: String, aliases: Set<String>): Boolean {
        if (value.isBlank()) return false
        return aliases.any { alias ->
            value == alias || value.startsWith("$alias ") || value.endsWith(" $alias") || value.contains(" $alias ")
        }
    }

    private fun normalize(value: String?): String = Normalizer.normalize(value.orEmpty(), Normalizer.Form.NFD)
        .replace("\\p{M}+".toRegex(), "")
        .lowercase()
        .replace("[^a-z0-9]+".toRegex(), " ")
        .trim()
}
