package com.example.anatolii

internal enum class CatalogGroup(val label: String, val category: Category) {
    OUTERWEAR("Верхній одяг", Category.OUTERWEAR),
    TOPS("Футболки, сорочки та кофти", Category.TOP),
    BOTTOMS("Штани, джинси та шорти", Category.BOTTOM),
    SHOES("Взуття", Category.SHOES),
    HEADWEAR("Головні убори", Category.ACCESSORY),
    ACCESSORIES("Аксесуари", Category.ACCESSORY)
}

internal object WardrobeCatalog {
    val groups: Map<CatalogGroup, List<ItemDraft>> = mapOf(
        CatalogGroup.OUTERWEAR to listOf(
            garment(CatalogGroup.OUTERWEAR, "Пухова куртка", "Чорний", Warmth.WARM, "зима, прогулянка"),
            garment(CatalogGroup.OUTERWEAR, "Вовняне пальто", "Сірий", Warmth.WARM, "зима, робота"),
            garment(CatalogGroup.OUTERWEAR, "Утеплена парка", "Темно-зелений", Warmth.WARM, "зима, щоденний одяг"),
            garment(CatalogGroup.OUTERWEAR, "Плащ", "Пісочний", Warmth.MEDIUM, "весна й осінь, зустріч"),
            garment(CatalogGroup.OUTERWEAR, "Дощовик з капюшоном", "Жовтий", Warmth.LIGHT, "дощ, прогулянка"),
            garment(CatalogGroup.OUTERWEAR, "Джинсова куртка", "Блакитний", Warmth.MEDIUM, "весна, щоденний одяг"),
            garment(CatalogGroup.OUTERWEAR, "Легка вітрівка", "Синій", Warmth.LIGHT, "вітер, пробіжка"),
            garment(CatalogGroup.OUTERWEAR, "Стьобаний жилет", "Бордовий", Warmth.MEDIUM, "осінь, прогулянка")
        ),
        CatalogGroup.TOPS to listOf(
            garment(CatalogGroup.TOPS, "Бавовняна футболка", "Білий", Warmth.LIGHT, "літо, щоденний одяг"),
            garment(CatalogGroup.TOPS, "Спортивна футболка", "Бірюзовий", Warmth.LIGHT, "літо, пробіжка"),
            garment(CatalogGroup.TOPS, "Лляна сорочка", "Молочний", Warmth.LIGHT, "літо, зустріч"),
            garment(CatalogGroup.TOPS, "Класична сорочка", "Блакитний", Warmth.LIGHT, "робота, діловий стиль"),
            garment(CatalogGroup.TOPS, "Фланелева сорочка", "Червоний", Warmth.MEDIUM, "осінь, щоденний одяг"),
            garment(CatalogGroup.TOPS, "Кофта з капюшоном", "Сірий", Warmth.MEDIUM, "весна, прогулянка"),
            garment(CatalogGroup.TOPS, "Вовняний светр", "Темно-синій", Warmth.WARM, "зима, робота"),
            garment(CatalogGroup.TOPS, "В’язана кофта на ґудзиках", "Бежевий", Warmth.WARM, "осінь і зима, зустріч")
        ),
        CatalogGroup.BOTTOMS to listOf(
            garment(CatalogGroup.BOTTOMS, "Прямі джинси", "Темно-синій", Warmth.MEDIUM, "щоденний одяг"),
            garment(CatalogGroup.BOTTOMS, "Класичні штани", "Графітовий", Warmth.MEDIUM, "робота, діловий стиль"),
            garment(CatalogGroup.BOTTOMS, "Лляні штани", "Бежевий", Warmth.LIGHT, "літо, зустріч"),
            garment(CatalogGroup.BOTTOMS, "Утеплені штани", "Чорний", Warmth.WARM, "зима, прогулянка"),
            garment(CatalogGroup.BOTTOMS, "Штани з накладними кишенями", "Оливковий", Warmth.MEDIUM, "осінь, прогулянка"),
            garment(CatalogGroup.BOTTOMS, "Спортивні штани", "Сірий", Warmth.MEDIUM, "весна й осінь, пробіжка"),
            garment(CatalogGroup.BOTTOMS, "Джинсові шорти", "Блакитний", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.BOTTOMS, "Бігові шорти", "Чорний", Warmth.LIGHT, "літо, пробіжка")
        ),
        CatalogGroup.SHOES to listOf(
            garment(CatalogGroup.SHOES, "Бігові кросівки", "Синій", Warmth.LIGHT, "пробіжка"),
            garment(CatalogGroup.SHOES, "Повсякденні кеди", "Білий", Warmth.MEDIUM, "весна, прогулянка"),
            garment(CatalogGroup.SHOES, "Шкіряні туфлі", "Чорний", Warmth.MEDIUM, "робота, діловий стиль"),
            garment(CatalogGroup.SHOES, "Замшеві мокасини", "Коричневий", Warmth.LIGHT, "весна й літо, зустріч"),
            garment(CatalogGroup.SHOES, "Літні сандалі", "Пісочний", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.SHOES, "Водостійкі черевики", "Оливковий", Warmth.MEDIUM, "дощ, прогулянка"),
            garment(CatalogGroup.SHOES, "Зимові чоботи", "Чорний", Warmth.WARM, "зима, мороз"),
            garment(CatalogGroup.SHOES, "Утеплені черевики", "Коричневий", Warmth.WARM, "зима, щоденний одяг")
        ),
        CatalogGroup.HEADWEAR to listOf(
            garment(CatalogGroup.HEADWEAR, "В’язана шапка", "Бордовий", Warmth.WARM, "зима, прогулянка"),
            garment(CatalogGroup.HEADWEAR, "Шапка-вушанка", "Сірий", Warmth.WARM, "зима, мороз"),
            garment(CatalogGroup.HEADWEAR, "Спортивна пов’язка", "Синій", Warmth.MEDIUM, "прохолода, пробіжка"),
            garment(CatalogGroup.HEADWEAR, "Бавовняна кепка", "Бежевий", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.HEADWEAR, "Панама", "Оливковий", Warmth.LIGHT, "літо, сонце"),
            garment(CatalogGroup.HEADWEAR, "Солом’яний капелюх", "Пісочний", Warmth.LIGHT, "літо, сонце"),
            garment(CatalogGroup.HEADWEAR, "Фетровий капелюх", "Темно-коричневий", Warmth.MEDIUM, "осінь, зустріч"),
            garment(CatalogGroup.HEADWEAR, "Вовняний берет", "Темно-синій", Warmth.WARM, "осінь і зима, зустріч")
        ),
        CatalogGroup.ACCESSORIES to listOf(
            garment(CatalogGroup.ACCESSORIES, "Вовняний шарф", "Сірий", Warmth.WARM, "зима, робота"),
            garment(CatalogGroup.ACCESSORIES, "Утеплені рукавиці", "Чорний", Warmth.WARM, "зима, мороз"),
            garment(CatalogGroup.ACCESSORIES, "Шовкова хустка", "Фіолетовий", Warmth.LIGHT, "весна, зустріч"),
            garment(CatalogGroup.ACCESSORIES, "Шкіряний ремінь", "Коричневий", Warmth.LIGHT, "робота, діловий стиль"),
            garment(CatalogGroup.ACCESSORIES, "Сонцезахисні окуляри", "Чорний", Warmth.LIGHT, "літо, сонце"),
            garment(CatalogGroup.ACCESSORIES, "Міський наплічник", "Темно-зелений", Warmth.LIGHT, "щоденний одяг"),
            garment(CatalogGroup.ACCESSORIES, "Вечірня сумка", "Бордовий", Warmth.LIGHT, "зустріч, ошатний стиль"),
            garment(CatalogGroup.ACCESSORIES, "Складана парасоля", "Темно-синій", Warmth.LIGHT, "дощ, прогулянка")
        )
    )

    private fun garment(group: CatalogGroup, name: String, color: String, warmth: Warmth, occasion: String) =
        ItemDraft(name, group.category, color, warmth, "$name · $occasion")
}

internal fun ItemDraft.matchesCatalogItem(item: WardrobeItem): Boolean =
    category == item.category && catalogKey(name) == catalogKey(item.name) &&
        catalogKey(color) == catalogKey(item.color)

private val spaces = Regex("\\s+")
private fun catalogKey(value: String): String = value.trim().replace(spaces, " ").lowercase()
