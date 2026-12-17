package com.example.anatolii

internal data class WardrobeCardDetails(val category: String, val season: String?, val purpose: String?)

private val descriptionSeparators = Regex("\\s*[,;·]\\s*")
private val seasonNames = Regex(
    "(?:весна|літо|осінь|зима)(?:\\s*(?:і|й|та|/|[-–])\\s*(?:весна|літо|осінь|зима))*" +
        "|демісезон|всесезонний|весняний|літній|осінній|зимовий|усі сезони|всі сезони|цілорічно",
    RegexOption.IGNORE_CASE
)
private val headwearName = Regex(
    """(?:^|\s)(?:шапк|кепк|панам|капелюх|берет|бейсболк|балаклав|кашкет|чепц)""",
    RegexOption.IGNORE_CASE
)

internal fun WardrobeItem.cardDetails(): WardrobeCardDetails {
    val categoryLabel = when (category) {
        Category.OUTERWEAR -> "${CatalogGroup.OUTERWEAR.icon} ${category.label}"
        Category.TOP -> "${CatalogGroup.TOPS.icon} ${category.label}"
        Category.BOTTOM -> "${CatalogGroup.BOTTOMS.icon} ${category.label}"
        Category.SHOES -> "${CatalogGroup.SHOES.icon} ${category.label}"
        Category.ONE_PIECE -> "👗 ${category.label}"
        Category.ACCESSORY -> if (headwearName.containsMatchIn(name)) {
            "${CatalogGroup.HEADWEAR.icon} Головний убір"
        } else {
            "${CatalogGroup.ACCESSORIES.icon} ${category.label}"
        }
    }
    val description = use.orEmpty().trim()
    val details = description
        .let { if (catalogKey(it.substringBefore('·')) == catalogKey(name)) it.substringAfter('·', "") else it }
        .split(descriptionSeparators)
        .map(String::trim)
        .filter(String::isNotBlank)
    val (seasons, purposes) = details.partition(seasonNames::matches)
    return WardrobeCardDetails(
        categoryLabel,
        seasons.joinToString(", ").ifEmpty { null },
        purposes.joinToString(", ").ifEmpty { null }
    )
}
