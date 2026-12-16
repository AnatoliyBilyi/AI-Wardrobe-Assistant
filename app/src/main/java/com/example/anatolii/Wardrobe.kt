package com.example.anatolii

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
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

class WardrobeStore(context: Context) : SQLiteOpenHelper(context, "wardrobe.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE items (
                id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL,
                color TEXT NOT NULL, warmth TEXT NOT NULL, intended_use TEXT
            )""".trimIndent()
        )
        createHistory(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        check(oldVersion == 1 && newVersion == 2)
        createHistory(db)
    }

    private fun createHistory(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE recommendation_history (
                id INTEGER PRIMARY KEY, request_id TEXT UNIQUE NOT NULL, created_at INTEGER NOT NULL,
                city TEXT NOT NULL, purpose TEXT NOT NULL, excluded_item_id TEXT,
                status TEXT NOT NULL DEFAULT 'ready' CHECK(status = 'ready'), snapshot TEXT NOT NULL
            )""".trimIndent()
        )
    }

    fun recordRecommendation(record: RecommendationHistory) {
        val values = ContentValues().apply {
            put("request_id", record.requestId)
            put("created_at", record.createdAt)
            put("city", record.city)
            put("purpose", record.purpose)
            put("excluded_item_id", record.excludedItemId)
            put("snapshot", record.snapshot.toJson().toString())
        }
        // An already saved request keeps its original snapshot.
        val database = writableDatabase
        val rowId = database.insertWithOnConflict(
            "recommendation_history", null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        if (rowId == -1L) {
            val alreadyStored = database.query(
                "recommendation_history", arrayOf("id"), "request_id = ?", arrayOf(record.requestId),
                null, null, null
            ).use { it.moveToFirst() }
            if (!alreadyStored) throw SQLiteException("Could not insert recommendation history")
        }
    }

    fun history(): List<RecommendationHistory> = buildList {
        readableDatabase.query(
            "recommendation_history", arrayOf("request_id", "created_at", "city", "purpose", "excluded_item_id", "snapshot"),
            null, null, null, null, "created_at DESC, id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                add(
                    RecommendationHistory(
                        cursor.getString(0), cursor.getLong(1), cursor.getString(2), cursor.getString(3),
                        cursor.getString(4), RecommendationSnapshot.fromJson(cursor.getString(5))
                    )
                )
            }
        }
    }

    fun deleteRecommendation(requestId: String) {
        writableDatabase.delete("recommendation_history", "request_id = ?", arrayOf(requestId))
    }

    fun clearHistory() {
        writableDatabase.delete("recommendation_history", null, null)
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
