package com.example.anatolii

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class WardrobeMvpTest {
    @Test fun wardrobeCrudSurvivesReopeningDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "wardrobe-test").toFile()
        val isolated = object : ContextWrapper(context) {
            override fun getDatabasePath(name: String): File = File(folder, name)
            override fun openOrCreateDatabase(
                name: String,
                mode: Int,
                factory: android.database.sqlite.SQLiteDatabase.CursorFactory?,
                errorHandler: android.database.DatabaseErrorHandler?
            ) = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).path, factory, errorHandler)
        }
        try {
            val item = WardrobeItem("test-a", "Светр", Category.TOP, "синій", Warmth.WARM, null)
            WardrobeStore(isolated).use { it.save(item, isNew = true) }
            WardrobeStore(isolated).use { store ->
                assertEquals(listOf(item), store.list())
                store.save(item.copy(name = "Теплий светр"), isNew = false)
            }
            WardrobeStore(isolated).use { store ->
                assertEquals("Теплий светр", store.list().single().name)
                store.delete(item.id)
            }
            WardrobeStore(isolated).use { assertEquals(emptyList<WardrobeItem>(), it.list()) }
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test fun responseParserRejectsMalformedJsonAndUnknownItems() {
        val items = listOf(
            WardrobeItem("top", "Светр", Category.TOP, "синій", Warmth.WARM, null),
            WardrobeItem("bottom", "Штани", Category.BOTTOM, "чорний", Warmth.MEDIUM, null),
            WardrobeItem("shoes", "Черевики", Category.SHOES, "чорний", Warmth.WARM, null)
        )
        val valid = """{"status":"success","item_ids":["top","bottom","shoes"],"reason_codes":["weather"],
            "weather":{"source":"Open-Meteo","place":"Львів","local_time":"2026-12-15T10:00",
            "temperature_c":1.5,"weather_code":3}}"""
        assertEquals(items, WardrobeApi.parseRecommendation(valid, items).items)
        assertThrows(JSONException::class.java) { WardrobeApi.parseRecommendation("{", items) }
        assertThrows(JSONException::class.java) {
            WardrobeApi.parseRecommendation(valid.replace("\"shoes\"", "\"absent\""), items)
        }
        val alternate = items[0].copy(id = "alternate")
        assertThrows(JSONException::class.java) { WardrobeApi.parseRecommendation(valid, items + alternate, "top") }
        val replaced = valid.replace("\"top\"", "\"alternate\"")
        assertEquals(listOf(alternate, items[1], items[2]),
            WardrobeApi.parseRecommendation(replaced, items + alternate, "top").items)
    }
}
