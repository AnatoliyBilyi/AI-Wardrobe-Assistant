package com.example.anatolii

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Retrofit
import java.io.File

@RunWith(AndroidJUnit4::class)
class WardrobeMvpTest {
    @Test fun recentCitiesPersistDeduplicateReorderAndClear() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = "recent_cities_test_${java.util.UUID.randomUUID()}"
        val preferences = context.getSharedPreferences(file, Context.MODE_PRIVATE)
        val kyiv = Location("Київ", 50.45, 30.52, null, "Україна")
        val lviv = Location("Львів", 49.84, 24.03, "Львівська область", "Україна")
        val odesa = Location("Одеса", 46.48, 30.73, null, "Україна")
        val kharkiv = Location("Харків", 49.99, 36.23, null, "Україна")
        try {
            val history = RecentCities(preferences)
            listOf(kyiv, lviv, odesa, kharkiv).forEach(history::remember)
            assertEquals(listOf(kharkiv, odesa, lviv), RecentCities(preferences).read())
            assertEquals(listOf(lviv, kharkiv, odesa), history.remember(lviv))
            history.clear()
            assertEquals(emptyList<Location>(), RecentCities(preferences).read())
        } finally {
            context.deleteSharedPreferences(file)
        }
    }

    @Test fun parsesActualWeatherProviderAndMarksStaleData() {
        val payload = JSONObject("""{"place":"Львів","local_time":"2026-12-17T12:00",
            "source":"WeatherAPI.com","temperature_c":2.5,"weather_code":68,"stale":true}""")
        val weather = RecommendationMapper.parseWeather(payload)
        assertEquals(WeatherSource.WEATHER_API, weather.source)
        assertEquals("WeatherAPI.com · з кешу", weather.sourceLabel)
        assertEquals("дощ зі снігом", weather.condition)

        payload.put("source", "Open-Meteo").remove("stale")
        val legacy = RecommendationMapper.parseWeather(payload)
        assertEquals(WeatherSource.OPEN_METEO, legacy.source)
        assertFalse(legacy.stale)
        payload.put("source", "unknown")
        assertThrows(JSONException::class.java) { RecommendationMapper.parseWeather(payload) }
    }

    @Test fun catalogTypesAreSentInExistingUseFieldAndIdsResolveToUkrainianNames() {
        val categories = listOf(Category.TOP, Category.BOTTOM, Category.SHOES, Category.ACCESSORY)
        val items = categories.map { category ->
            WardrobeCatalog.examples.first { it.category == category }
        }
        val city = Location("Львів", 49.84, 24.03, null, null)
        val payload = RecommendationMapper.encodeRequest(RecommendationRequest(city, "Прогулянка", items, null))
        val wardrobe = payload.getJSONArray("wardrobe")
        items.forEachIndexed { index, item ->
            val wire = wardrobe.getJSONObject(index)
            assertFalse(wire.has("name"))
            assertEquals(item.id, wire.getString("id"))
            assertEquals(item.category.code, wire.getString("category"))
            assertEquals(item.use, wire.getString("use"))
        }
        val ids = org.json.JSONArray(items.map(WardrobeItem::id))
        val response = """{"status":"success","item_ids":$ids,
            "reason_codes":["weather"],"weather":{"source":"Open-Meteo","place":"Львів",
            "local_time":"2026-12-17T12:00","temperature_c":12.0,"weather_code":3}}"""
        assertEquals(items, RecommendationMapper.parseRecommendation(response, items).items)
    }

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
            val examples = WardrobeCatalog.examples
            val editedExample = examples.first().copy(name = "Моє вовняне пальто")
            WardrobeStore(isolated).use { store ->
                assertEquals(examples.toSet(), store.list().toSet())
                store.save(item, isNew = true)
                store.save(editedExample, isNew = false)
            }
            WardrobeStore(isolated).use { store ->
                assertEquals(item, store.list().single { !it.isExample })
                assertEquals(editedExample, store.list().single { it.id == editedExample.id })
                store.save(item.copy(name = "Теплий светр"), isNew = false)
            }
            WardrobeStore(isolated).use { store ->
                assertEquals("Теплий светр", store.list().single { !it.isExample }.name)
                store.delete(item.id)
                store.list().forEach { store.delete(it.id) }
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
        assertEquals(items, RecommendationMapper.parseRecommendation(valid, items).items)
        assertThrows(JSONException::class.java) { RecommendationMapper.parseRecommendation("{", items) }
        assertThrows(JSONException::class.java) {
            RecommendationMapper.parseRecommendation(valid.replace("\"shoes\"", "\"absent\""), items)
        }
        assertThrows(JSONException::class.java) {
            RecommendationMapper.parseRecommendation(valid.replace("\"shoes\"", "\"top\""), items)
        }
        val alternate = items[0].copy(id = "alternate")
        assertThrows(JSONException::class.java) { RecommendationMapper.parseRecommendation(valid, items + alternate, "top") }
        val replaced = valid.replace("\"top\"", "\"alternate\"")
        assertEquals(listOf(alternate, items[1], items[2]),
            RecommendationMapper.parseRecommendation(replaced, items + alternate, "top").items)
    }

    @Test fun requestOnlyAddsExclusionForRepeatAndKeepsFullWardrobe() {
        val city = Location("Lviv", 49.84, 24.03, null, null)
        val item = WardrobeItem("boots", "Boots", Category.SHOES, "black", Warmth.WARM, null)
        val request = RecommendationRequest(city, "Walk", listOf(item), null)
        val normal = RecommendationMapper.encodeRequest(request)
        val repeated = RecommendationMapper.encodeRequest(request.copy(excludedItemId = item.id))

        assertFalse(normal.has("excluded_item_id"))
        assertEquals("boots", repeated.getString("excluded_item_id"))
        assertEquals("boots", repeated.getJSONArray("wardrobe").getJSONObject(0).getString("id"))
        assertEquals("Lviv", repeated.getJSONObject("location").getString("name"))
        assertEquals("Walk", repeated.getString("purpose"))
    }

    @Test fun noSuitableOutfitKeepsWeatherWithoutCreatingHistorySnapshot() {
        val json = """{"status":"no_suitable_outfit","item_ids":[],"reason_codes":[],
            "weather":{"source":"Open-Meteo","place":"Lviv","local_time":"2026-12-15T10:00",
            "temperature_c":1.5,"weather_code":3}}"""
        val recommendation = RecommendationMapper.parseRecommendation(json, emptyList())

        assertEquals(1.5, recommendation.weather.temperature, 0.0)
        assertEquals(emptyList<WardrobeItem>(), recommendation.items)
        org.junit.Assert.assertNull(RecommendationSnapshot.fromResult(recommendation))
    }

    @Test fun realRepositorySendsExclusionAndMapsResponseWithoutNetwork() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val payload = Buffer().apply { requireNotNull(request.body).writeTo(this) }.readUtf8()
            assertEquals("/recommendations", request.url.encodedPath)
            assertEquals("boots", JSONObject(payload).getString("excluded_item_id"))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"status":"no_suitable_outfit","item_ids":[],"reason_codes":[],
                    "weather":{"source":"Open-Meteo","place":"Lviv","local_time":"2026-12-15T10:00",
                    "temperature_c":1.5,"weather_code":3}}""".toResponseBody())
                .build()
        }.build()
        val routes = Retrofit.Builder().baseUrl("https://example.invalid/").client(client).build()
            .create(WardrobeRoutes::class.java)
        val repository = RemoteRecommendationRepository(WardrobeApi(routes))
        val city = Location("Lviv", 49.84, 24.03, null, null)
        val boots = WardrobeItem("boots", "Boots", Category.SHOES, "black", Warmth.WARM, null)

        val result = repository.recommend(RecommendationRequest(city, "Walk", listOf(boots), boots.id))
        assertEquals(emptyList<WardrobeItem>(), result.items)
        assertEquals("Lviv", result.weather.place)
    }

    @Test fun remoteFailuresKeepHttpAndInvalidJsonCategories() = runBlocking {
        val location = Location("Lviv", 49.84, 24.03, null, null)
        val cases = listOf(
            Triple(503, """{"code":"ai_unavailable"}""", RecommendationError.AI_UNAVAILABLE),
            Triple(503, """{"code":"weather_unavailable"}""", RecommendationError.WEATHER_UNAVAILABLE),
            Triple(502, "<html>", RecommendationError.BACKEND_UNAVAILABLE),
            Triple(200, "{", RecommendationError.INVALID_RESPONSE)
        )
        for ((code, body, expected) in cases) {
            val client = OkHttpClient.Builder().addInterceptor { chain ->
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(code).message("Synthetic").body(body.toResponseBody()).build()
            }.build()
            val failure = runCatching { repository(client).weather(location) }.exceptionOrNull()
            assertEquals(expected, (failure as? RecommendationFailure)?.error)
        }
    }

    @Test fun checksHealthAndRejectsAProxyPage() = runBlocking {
        val responses = ArrayDeque(listOf("""{"status":"ok"}""", "<html>Starting</html>"))
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            assertEquals("/health", chain.request().url.encodedPath)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("Synthetic").body(responses.removeFirst().toResponseBody()).build()
        }.build()
        val repository = repository(client)
        repository.checkBackend()
        val failure = runCatching { repository.checkBackend() }.exceptionOrNull() as RecommendationFailure
        assertEquals(RecommendationError.BACKEND_UNAVAILABLE, failure.error)
    }

    @Test fun deviceOfflineDoesNotBecomeAnUpstreamError() = runBlocking {
        var offline = true
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor {
            calls++
            throw java.net.UnknownHostException("Synthetic connection failure")
        }.build()
        val repository = repository(client) { offline }

        val offlineFailure = runCatching { repository.search("Lviv") }.exceptionOrNull() as RecommendationFailure
        assertEquals(RecommendationError.DEVICE_OFFLINE, offlineFailure.error)
        assertEquals(0, calls)

        offline = false
        val connectionFailure = runCatching { repository.search("Lviv") }.exceptionOrNull() as RecommendationFailure
        assertEquals(RecommendationError.NETWORK_UNAVAILABLE, connectionFailure.error)
        assertEquals(2, calls)
    }

    private fun repository(
        client: OkHttpClient, isDeviceOffline: () -> Boolean = { false }
    ): RecommendationRepository {
        val routes = Retrofit.Builder().baseUrl("https://example.invalid/").client(client).build()
            .create(WardrobeRoutes::class.java)
        return RemoteRecommendationRepository(WardrobeApi(routes, isDeviceOffline))
    }
}
