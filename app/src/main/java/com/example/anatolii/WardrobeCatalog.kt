package com.example.anatolii

internal enum class CatalogGroup(val icon: String, val label: String, val category: Category) {
    OUTERWEAR("🧥", "Верхній одяг", Category.OUTERWEAR),
    TOPS("👕", "Футболки та кофти", Category.TOP),
    BOTTOMS("👖", "Штани та шорти", Category.BOTTOM),
    SHOES("👟", "Взуття", Category.SHOES),
    HEADWEAR("🧢", "Головні убори", Category.ACCESSORY),
    ACCESSORIES("🎒", "Аксесуари", Category.ACCESSORY)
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
            garment(CatalogGroup.OUTERWEAR, "Стьобаний жилет", "Бордовий", Warmth.MEDIUM, "осінь, прогулянка"),
            garment(CatalogGroup.OUTERWEAR, "Тренч", "Карамельний", Warmth.MEDIUM, "весна й осінь, діловий стиль"),
            garment(CatalogGroup.OUTERWEAR, "Короткий пуховик", "Молочний", Warmth.WARM, "зима, місто"),
            garment(CatalogGroup.OUTERWEAR, "Дублянка", "Коричневий", Warmth.WARM, "зима, щоденний одяг"),
            garment(CatalogGroup.OUTERWEAR, "Куртка з вовняною підкладкою", "Темно-синій", Warmth.WARM, "зима, зустріч"),
            garment(CatalogGroup.OUTERWEAR, "Куртка-бомбер", "Бордовий", Warmth.MEDIUM, "осінь, міський стиль"),
            garment(CatalogGroup.OUTERWEAR, "Замшева куртка", "Каштановий", Warmth.MEDIUM, "весна, зустріч"),
            garment(CatalogGroup.OUTERWEAR, "Мембранна куртка", "Помаранчевий", Warmth.LIGHT, "дощ, похід"),
            garment(CatalogGroup.OUTERWEAR, "Флісова куртка", "Графітовий", Warmth.MEDIUM, "осінь, похід"),
            garment(CatalogGroup.OUTERWEAR, "Лляний піджак", "Молочний", Warmth.LIGHT, "літо, робота"),
            garment(CatalogGroup.OUTERWEAR, "Вовняний жакет", "Шоколадний", Warmth.WARM, "прохолода, діловий стиль"),
            garment(CatalogGroup.OUTERWEAR, "Спортивний жилет", "Бірюзовий", Warmth.LIGHT, "весна, пробіжка"),
            garment(CatalogGroup.OUTERWEAR, "Шкіряна куртка", "Чорний", Warmth.MEDIUM, "осінь, міський стиль")
        ),
        CatalogGroup.TOPS to listOf(
            garment(CatalogGroup.TOPS, "Бавовняна футболка", "Білий", Warmth.LIGHT, "літо, щоденний одяг"),
            garment(CatalogGroup.TOPS, "Спортивна футболка", "Бірюзовий", Warmth.LIGHT, "літо, пробіжка"),
            garment(CatalogGroup.TOPS, "Лляна сорочка", "Молочний", Warmth.LIGHT, "літо, зустріч"),
            garment(CatalogGroup.TOPS, "Класична сорочка", "Блакитний", Warmth.LIGHT, "робота, діловий стиль"),
            garment(CatalogGroup.TOPS, "Фланелева сорочка", "Червоний", Warmth.MEDIUM, "осінь, щоденний одяг"),
            garment(CatalogGroup.TOPS, "Кофта з капюшоном", "Сірий", Warmth.MEDIUM, "весна, прогулянка"),
            garment(CatalogGroup.TOPS, "Вовняний светр", "Темно-синій", Warmth.WARM, "зима, робота"),
            garment(CatalogGroup.TOPS, "В’язана кофта на ґудзиках", "Бежевий", Warmth.WARM, "осінь і зима, зустріч"),
            garment(CatalogGroup.TOPS, "Футболка в смужку", "Біло-синій", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.TOPS, "Поло", "М’ятний", Warmth.LIGHT, "літо, стриманий стиль"),
            garment(CatalogGroup.TOPS, "Сорочка в клітинку", "Зелений", Warmth.MEDIUM, "осінь, щоденний одяг"),
            garment(CatalogGroup.TOPS, "Джинсова сорочка", "Темно-синій", Warmth.MEDIUM, "весна, міський стиль"),
            garment(CatalogGroup.TOPS, "Шовкова блузка", "Вишневий", Warmth.LIGHT, "літо, зустріч"),
            garment(CatalogGroup.TOPS, "Блузка з довгим рукавом", "Кремовий", Warmth.MEDIUM, "весна, робота"),
            garment(CatalogGroup.TOPS, "Лляна майка", "Пісочний", Warmth.LIGHT, "літо, спека"),
            garment(CatalogGroup.TOPS, "Водолазка", "Чорний", Warmth.WARM, "зима, діловий стиль"),
            garment(CatalogGroup.TOPS, "Кашеміровий джемпер", "Бузковий", Warmth.WARM, "зима, зустріч"),
            garment(CatalogGroup.TOPS, "Трикотажна кофта на блискавці", "Бірюзовий", Warmth.MEDIUM, "прохолода, спорт"),
            garment(CatalogGroup.TOPS, "Світшот", "Теракотовий", Warmth.MEDIUM, "весна, прогулянка"),
            garment(CatalogGroup.TOPS, "Термокофта", "Графітовий", Warmth.WARM, "мороз, похід")
        ),
        CatalogGroup.BOTTOMS to listOf(
            garment(CatalogGroup.BOTTOMS, "Прямі джинси", "Темно-синій", Warmth.MEDIUM, "щоденний одяг"),
            garment(CatalogGroup.BOTTOMS, "Класичні штани", "Графітовий", Warmth.MEDIUM, "робота, діловий стиль"),
            garment(CatalogGroup.BOTTOMS, "Лляні штани", "Бежевий", Warmth.LIGHT, "літо, зустріч"),
            garment(CatalogGroup.BOTTOMS, "Утеплені штани", "Чорний", Warmth.WARM, "зима, прогулянка"),
            garment(CatalogGroup.BOTTOMS, "Штани з накладними кишенями", "Оливковий", Warmth.MEDIUM, "осінь, прогулянка"),
            garment(CatalogGroup.BOTTOMS, "Спортивні штани", "Сірий", Warmth.MEDIUM, "весна й осінь, пробіжка"),
            garment(CatalogGroup.BOTTOMS, "Джинсові шорти", "Блакитний", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.BOTTOMS, "Бігові шорти", "Чорний", Warmth.LIGHT, "літо, пробіжка"),
            garment(CatalogGroup.BOTTOMS, "Розкльошені джинси", "Індиговий", Warmth.MEDIUM, "весна, міський стиль"),
            garment(CatalogGroup.BOTTOMS, "Вільні джинси", "Сірий", Warmth.MEDIUM, "осінь, щоденний одяг"),
            garment(CatalogGroup.BOTTOMS, "Саржеві штани", "Хакі", Warmth.MEDIUM, "весна, робота"),
            garment(CatalogGroup.BOTTOMS, "Штани в смужку", "Чорно-білий", Warmth.MEDIUM, "осінь, діловий стиль"),
            garment(CatalogGroup.BOTTOMS, "Вельветові штани", "Коричневий", Warmth.WARM, "осінь і зима, прогулянка"),
            garment(CatalogGroup.BOTTOMS, "Вовняні штани", "Темно-синій", Warmth.WARM, "зима, робота"),
            garment(CatalogGroup.BOTTOMS, "Широкі штани з віскози", "Молочний", Warmth.LIGHT, "літо, зустріч"),
            garment(CatalogGroup.BOTTOMS, "Водостійкі штани", "Графітовий", Warmth.MEDIUM, "дощ, похід"),
            garment(CatalogGroup.BOTTOMS, "Бігові легінси", "Фіолетовий", Warmth.MEDIUM, "прохолода, пробіжка"),
            garment(CatalogGroup.BOTTOMS, "Теплі легінси", "Чорний", Warmth.WARM, "зима, пробіжка"),
            garment(CatalogGroup.BOTTOMS, "Лляні шорти", "Теракотовий", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.BOTTOMS, "Шорти-бермуди", "Пісочний", Warmth.LIGHT, "літо, щоденний одяг")
        ),
        CatalogGroup.SHOES to listOf(
            garment(CatalogGroup.SHOES, "Бігові кросівки", "Синій", Warmth.LIGHT, "пробіжка"),
            garment(CatalogGroup.SHOES, "Повсякденні кеди", "Білий", Warmth.MEDIUM, "весна, прогулянка"),
            garment(CatalogGroup.SHOES, "Шкіряні туфлі", "Чорний", Warmth.MEDIUM, "робота, діловий стиль"),
            garment(CatalogGroup.SHOES, "Замшеві мокасини", "Коричневий", Warmth.LIGHT, "весна й літо, зустріч"),
            garment(CatalogGroup.SHOES, "Літні сандалі", "Пісочний", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.SHOES, "Водостійкі черевики", "Оливковий", Warmth.MEDIUM, "дощ, прогулянка"),
            garment(CatalogGroup.SHOES, "Зимові чоботи", "Чорний", Warmth.WARM, "зима, мороз"),
            garment(CatalogGroup.SHOES, "Утеплені черевики", "Коричневий", Warmth.WARM, "зима, щоденний одяг"),
            garment(CatalogGroup.SHOES, "Кросівки для походів", "Темно-зелений", Warmth.MEDIUM, "весна й осінь, похід"),
            garment(CatalogGroup.SHOES, "Сітчасті кросівки", "Помаранчевий", Warmth.LIGHT, "спека, пробіжка"),
            garment(CatalogGroup.SHOES, "Баскетбольні кросівки", "Бордовий", Warmth.MEDIUM, "зал, спорт"),
            garment(CatalogGroup.SHOES, "Текстильні кеди", "Блакитний", Warmth.LIGHT, "літо, міський стиль"),
            garment(CatalogGroup.SHOES, "Шкіряні лофери", "Темно-коричневий", Warmth.MEDIUM, "робота, зустріч"),
            garment(CatalogGroup.SHOES, "Балетки", "Пудровий", Warmth.LIGHT, "весна й літо, зустріч"),
            garment(CatalogGroup.SHOES, "Туфлі на стійких підборах", "Вишневий", Warmth.MEDIUM, "зустріч, ошатний стиль"),
            garment(CatalogGroup.SHOES, "Плетені босоніжки", "Молочний", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.SHOES, "Еспадрильї", "Пісочний", Warmth.LIGHT, "літо, відпочинок"),
            garment(CatalogGroup.SHOES, "Гумові чоботи", "Жовтий", Warmth.MEDIUM, "дощ, прогулянка"),
            garment(CatalogGroup.SHOES, "Черевики челсі", "Каштановий", Warmth.MEDIUM, "осінь, міський стиль"),
            garment(CatalogGroup.SHOES, "Високі утеплені чоботи", "Темно-синій", Warmth.WARM, "зима, сніг")
        ),
        CatalogGroup.HEADWEAR to listOf(
            garment(CatalogGroup.HEADWEAR, "В’язана шапка", "Бордовий", Warmth.WARM, "зима, прогулянка"),
            garment(CatalogGroup.HEADWEAR, "Шапка-вушанка", "Сірий", Warmth.WARM, "зима, мороз"),
            garment(CatalogGroup.HEADWEAR, "Спортивна пов’язка", "Синій", Warmth.MEDIUM, "прохолода, пробіжка"),
            garment(CatalogGroup.HEADWEAR, "Бавовняна кепка", "Бежевий", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.HEADWEAR, "Панама", "Оливковий", Warmth.LIGHT, "літо, сонце"),
            garment(CatalogGroup.HEADWEAR, "Солом’яний капелюх", "Пісочний", Warmth.LIGHT, "літо, сонце"),
            garment(CatalogGroup.HEADWEAR, "Фетровий капелюх", "Темно-коричневий", Warmth.MEDIUM, "осінь, зустріч"),
            garment(CatalogGroup.HEADWEAR, "Вовняний берет", "Темно-синій", Warmth.WARM, "осінь і зима, зустріч"),
            garment(CatalogGroup.HEADWEAR, "Флісова шапка", "Темно-зелений", Warmth.WARM, "зима, похід"),
            garment(CatalogGroup.HEADWEAR, "Спортивна шапка", "Графітовий", Warmth.MEDIUM, "прохолода, пробіжка"),
            garment(CatalogGroup.HEADWEAR, "Шапка з помпоном", "Молочний", Warmth.WARM, "зима, прогулянка"),
            garment(CatalogGroup.HEADWEAR, "Вовняна балаклава", "Чорний", Warmth.WARM, "мороз, активний відпочинок"),
            garment(CatalogGroup.HEADWEAR, "Кепка з козирком", "Червоний", Warmth.LIGHT, "літо, спорт"),
            garment(CatalogGroup.HEADWEAR, "Лляна кепка", "Сірий", Warmth.LIGHT, "літо, міський стиль"),
            garment(CatalogGroup.HEADWEAR, "Водостійка панама", "Синій", Warmth.MEDIUM, "дощ, похід"),
            garment(CatalogGroup.HEADWEAR, "Панама з широкими крисами", "Бежевий", Warmth.LIGHT, "літо, сонце"),
            garment(CatalogGroup.HEADWEAR, "Сонцезахисний козирок", "Білий", Warmth.LIGHT, "літо, пробіжка"),
            garment(CatalogGroup.HEADWEAR, "Джинсова панама", "Блакитний", Warmth.LIGHT, "весна й літо"),
            garment(CatalogGroup.HEADWEAR, "Трикотажний берет", "Фіолетовий", Warmth.MEDIUM, "весна, зустріч"),
            garment(CatalogGroup.HEADWEAR, "Капелюх із широкими крисами", "Каштановий", Warmth.MEDIUM, "осінь, ошатний стиль")
        ),
        CatalogGroup.ACCESSORIES to listOf(
            garment(CatalogGroup.ACCESSORIES, "Вовняний шарф", "Сірий", Warmth.WARM, "зима, робота"),
            garment(CatalogGroup.ACCESSORIES, "Утеплені рукавиці", "Чорний", Warmth.WARM, "зима, мороз"),
            garment(CatalogGroup.ACCESSORIES, "Шовкова хустка", "Фіолетовий", Warmth.LIGHT, "весна, зустріч"),
            garment(CatalogGroup.ACCESSORIES, "Шкіряний ремінь", "Коричневий", Warmth.LIGHT, "робота, діловий стиль"),
            garment(CatalogGroup.ACCESSORIES, "Сонцезахисні окуляри", "Чорний", Warmth.LIGHT, "літо, сонце"),
            garment(CatalogGroup.ACCESSORIES, "Міський наплічник", "Темно-зелений", Warmth.LIGHT, "щоденний одяг"),
            garment(CatalogGroup.ACCESSORIES, "Вечірня сумка", "Бордовий", Warmth.LIGHT, "зустріч, ошатний стиль"),
            garment(CatalogGroup.ACCESSORIES, "Складана парасоля", "Темно-синій", Warmth.LIGHT, "дощ, прогулянка"),
            garment(CatalogGroup.ACCESSORIES, "Лляний шарф", "М’ятний", Warmth.LIGHT, "весна, зустріч"),
            garment(CatalogGroup.ACCESSORIES, "Шарф-труба", "Темно-синій", Warmth.WARM, "мороз, прогулянка"),
            garment(CatalogGroup.ACCESSORIES, "Шкіряні рукавички", "Каштановий", Warmth.WARM, "осінь і зима, робота"),
            garment(CatalogGroup.ACCESSORIES, "Флісові рукавички", "Графітовий", Warmth.WARM, "зима, спорт"),
            garment(CatalogGroup.ACCESSORIES, "Тканинний пояс", "Оливковий", Warmth.LIGHT, "весна й літо, прогулянка"),
            garment(CatalogGroup.ACCESSORIES, "Спортивні окуляри", "Помаранчевий", Warmth.LIGHT, "літо, пробіжка"),
            garment(CatalogGroup.ACCESSORIES, "Сумка через плече", "Бежевий", Warmth.LIGHT, "місто, щоденний одяг"),
            garment(CatalogGroup.ACCESSORIES, "Поясна сумка", "Бірюзовий", Warmth.LIGHT, "літо, прогулянка"),
            garment(CatalogGroup.ACCESSORIES, "Похідний рюкзак", "Червоний", Warmth.LIGHT, "весна й осінь, похід"),
            garment(CatalogGroup.ACCESSORIES, "Плетена сумка", "Пісочний", Warmth.LIGHT, "літо, відпочинок"),
            garment(CatalogGroup.ACCESSORIES, "Краватка", "Бордовий", Warmth.LIGHT, "робота, діловий стиль"),
            garment(CatalogGroup.ACCESSORIES, "Наручний годинник", "Сріблястий", Warmth.LIGHT, "зустріч, діловий стиль")
        )
    )

    val examples: List<WardrobeItem> = run {
        val templates = groups.values.flatten().associateBy(ItemDraft::name)
        listOf(
            "Вовняне пальто", "Дощовик з капюшоном", "Легка вітрівка",
            "Вовняний светр", "Класична сорочка", "Кофта з капюшоном", "Спортивна футболка",
            "Утеплені штани", "Класичні штани", "Прямі джинси", "Бігові шорти",
            "Утеплені черевики", "Шкіряні туфлі", "Бігові кросівки", "Літні сандалі",
            "В’язана шапка", "Бавовняна кепка", "Вовняний шарф"
        ).mapIndexed { index, name ->
            requireNotNull(templates.getValue(name).toItem("example-${index + 1}"))
        }
    }

    private fun garment(group: CatalogGroup, name: String, color: String, warmth: Warmth, occasion: String) =
        ItemDraft(name, group.category, color, warmth, "$name · $occasion")
}

internal fun ItemDraft.matchesCatalogItem(item: WardrobeItem): Boolean =
    category == item.category && catalogKey(name) == catalogKey(item.name) &&
        catalogKey(color) == catalogKey(item.color)

internal val WardrobeItem.isExample: Boolean get() = id.startsWith("example-")

private val spaces = Regex("[\\s\\u00a0]+")
internal fun catalogKey(value: String): String =
    value.trim().replace(spaces, " ").replace('’', '\'').replace('ʼ', '\'').lowercase()
