package com.example.anatolii

import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class RecommendationHistoryTest {
    private val item = WardrobeItem("test-top", "Светр", Category.TOP, "синій", Warmth.WARM, "Щодня")
    private val weather = Weather("Львів", "2026-12-16T10:00", 1.5, 3)
    private val result = Recommendation(weather, listOf(item), listOf("weather", "purpose"))

    @Test
    fun keepsProviderInNewSnapshotsAndReadsSnapshotsWithoutSource() {
        val previous = requireNotNull(RecommendationSnapshot.fromResult(result))
        val legacy = previous.toJson()
        legacy.getJSONObject("weather").apply {
            remove("source")
            remove("stale")
        }
        assertEquals(previous, RecommendationSnapshot.fromJson(legacy.toString()))

        val fromWeatherApi = previous.copy(weather = weather.copy(source = WeatherSource.WEATHER_API, stale = true))
        assertEquals(fromWeatherApi, RecommendationSnapshot.fromJson(fromWeatherApi.toJson().toString()))
    }

    @Test
    fun migratesV1WithoutChangingWardrobeAndKeepsImmutableHistoryAfterReopen() = withTestDatabase { context ->
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath("wardrobe.db"), null).use { db ->
            db.execSQL(
                """CREATE TABLE items (
                    id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL,
                    color TEXT NOT NULL, warmth TEXT NOT NULL, intended_use TEXT
                )""".trimIndent()
            )
            db.execSQL("INSERT INTO items VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf(item.id, item.name, item.category.name, item.color, item.warmth.name, item.use))
            db.version = 1
        }
        val snapshot = checkNotNull(RecommendationSnapshot.fromResult(result))
        val first = RecommendationHistory("first", 100L, "Львів", "Робота", null, snapshot)
        val second = first.copy(
            requestId = "second", city = "Луцьк", purpose = "Прогулянка", excludedItemId = "excluded",
            snapshot = snapshot.copy(weather = weather.copy(place = "Луцьк"), items = listOf(item.copy(use = null)))
        )
        val changed = item.copy(name = "Новий светр")
        WardrobeStore(context).use { store ->
            assertEquals(listOf(item), store.list())
            assertEquals(2, store.readableDatabase.version)
            assertEquals(emptyList<RecommendationHistory>(), store.history())
            store.recordRecommendation(first)
            store.recordRecommendation(second)
            store.recordRecommendation(first.copy(purpose = "Дублікат"))
            store.save(changed, isNew = false)
        }
        WardrobeStore(context).use { store ->
            assertEquals(listOf(second, first), store.history())
            assertEquals(listOf(changed), store.list())
            store.delete(item.id)
            assertEquals(listOf(second, first), store.history())
            store.deleteRecommendation(second.requestId)
        }
        WardrobeStore(context).use { store ->
            assertEquals(listOf(first), store.history())
            store.save(item, isNew = true)
            store.clearHistory()
        }
        WardrobeStore(context).use { store ->
            assertEquals(emptyList<RecommendationHistory>(), store.history())
            assertEquals(listOf(item), store.list())
        }
    }

    @Test
    fun responsesWithoutOutfitsHaveNoSnapshot() {
        assertNull(RecommendationSnapshot.fromResult(result.copy(items = emptyList())))
    }

    @Test
    fun suppressedInsertIsReportedAsFailureUnlessThatRequestAlreadyExists() = withTestDatabase { context ->
        WardrobeStore(context).use { store ->
            store.writableDatabase.execSQL(
                """CREATE TRIGGER simulated_write_failure BEFORE INSERT ON recommendation_history
                    BEGIN SELECT RAISE(IGNORE); END""".trimIndent()
            )
            val record = RecommendationHistory(
                "failed", 100L, "Львів", "Робота", null, checkNotNull(RecommendationSnapshot.fromResult(result))
            )
            assertThrows(SQLiteException::class.java) { store.recordRecommendation(record) }
            assertEquals(emptyList<RecommendationHistory>(), store.history())
        }
    }

    private fun withTestDatabase(test: (ContextWrapper) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = Files.createTempDirectory(context.cacheDir.toPath(), "history-test").toFile()
        val isolated = object : ContextWrapper(context) {
            override fun getDatabasePath(name: String): File = File(folder, name)

            override fun openOrCreateDatabase(
                name: String,
                mode: Int,
                factory: SQLiteDatabase.CursorFactory?,
                errorHandler: DatabaseErrorHandler?
            ): SQLiteDatabase = SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).path, factory, errorHandler)
        }
        try {
            test(isolated)
        } finally {
            folder.deleteRecursively()
        }
    }
}
