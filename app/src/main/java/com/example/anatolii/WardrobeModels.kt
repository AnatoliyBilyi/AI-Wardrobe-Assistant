package com.example.anatolii

enum class Category(val code: String, val label: String) {
    TOP("top", "Верх"), BOTTOM("bottom", "Низ"), ONE_PIECE("one_piece", "Сукня / комбінезон"),
    OUTERWEAR("outerwear", "Верхній одяг"), SHOES("shoes", "Взуття"), ACCESSORY("accessory", "Аксесуар")
}

enum class Warmth(val code: String, val label: String) {
    LIGHT("light", "Легка"), MEDIUM("medium", "Середня"), WARM("warm", "Тепла")
}

data class WardrobeItem(
    val id: String,
    val name: String,
    val category: Category,
    val color: String,
    val warmth: Warmth,
    val use: String?
)
