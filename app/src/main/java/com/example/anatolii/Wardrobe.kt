package com.example.anatolii

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

enum class Category(val code: String, val label: String) {
    TOP("top", "Верх"), BOTTOM("bottom", "Низ"), ONE_PIECE("one_piece", "Сукня / комбінезон"),
    OUTERWEAR("outerwear", "Верхній одяг"), SHOES("shoes", "Взуття"), ACCESSORY("accessory", "Аксесуар")
}

enum class Warmth(val code: String, val label: String) {
    LIGHT("light", "Легка"), MEDIUM("medium", "Середня"), WARM("warm", "Тепла")
}

enum class Purpose(val label: String) {
    WORK("Робота"), WALK("Прогулянка"), RUN("Пробіжка"), MEETING("Зустріч"), OTHER("Інше")
}

data class WardrobeItem(
    val id: String,
    val name: String,
    val category: Category,
    val color: String,
    val warmth: Warmth,
    val use: String?
)

data class ItemDraft(
    val name: String = "",
    val category: Category = Category.TOP,
    val color: String = "",
    val warmth: Warmth = Warmth.MEDIUM,
    val use: String = ""
) {
    fun toItem(id: String = UUID.randomUUID().toString()): WardrobeItem? {
        val normalizedName = name.trim()
        val normalizedColor = color.trim()
        val normalizedUse = use.trim()
        if (normalizedName.length !in 1..80 || normalizedColor.length !in 1..80 || normalizedUse.length > 80) {
            return null
        }
        return WardrobeItem(id, normalizedName, category, normalizedColor, warmth, normalizedUse.ifEmpty { null })
    }
}

class WardrobeStore(context: Context) : SQLiteOpenHelper(context, "wardrobe.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE items (
                id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL,
                color TEXT NOT NULL, warmth TEXT NOT NULL, intended_use TEXT
            )""".trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing wardrobe migration from $oldVersion to $newVersion")
    }

    fun list(): List<WardrobeItem> = buildList {
        readableDatabase.query("items", null, null, null, null, null, "name COLLATE NOCASE, id").use { cursor ->
            while (cursor.moveToNext()) {
                val useColumn = cursor.getColumnIndexOrThrow("intended_use")
                add(
                    WardrobeItem(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        category = Category.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("category"))),
                        color = cursor.getString(cursor.getColumnIndexOrThrow("color")),
                        warmth = Warmth.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("warmth"))),
                        use = if (cursor.isNull(useColumn)) null else cursor.getString(useColumn)
                    )
                )
            }
        }
    }

    fun save(item: WardrobeItem, isNew: Boolean) {
        val values = ContentValues().apply {
            put("id", item.id)
            put("name", item.name)
            put("category", item.category.name)
            put("color", item.color)
            put("warmth", item.warmth.name)
            put("intended_use", item.use)
        }
        if (isNew) {
            writableDatabase.insertOrThrow("items", null, values)
        } else {
            check(writableDatabase.update("items", values, "id = ?", arrayOf(item.id)) == 1)
        }
    }

    fun delete(id: String) {
        writableDatabase.delete("items", "id = ?", arrayOf(id))
    }

    fun changeAndList(change: () -> Unit): List<WardrobeItem> {
        val database = writableDatabase
        database.beginTransaction()
        try {
            change()
            val items = list()
            database.setTransactionSuccessful()
            return items
        } finally {
            database.endTransaction()
        }
    }
}
