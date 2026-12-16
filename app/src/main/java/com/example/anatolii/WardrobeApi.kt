package com.example.anatolii

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Location(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val region: String?,
    val country: String?
) {
    val label: String get() = listOfNotNull(name, region, country).distinct().joinToString(", ")

    fun toJson() = JSONObject().put("name", name).put("latitude", latitude).put("longitude", longitude)
        .put("region", region).put("country", country)
}

data class Weather(
    val place: String,
    val localTime: String,
    val temperature: Double,
    val code: Int
) {
    val condition: String get() = when (code) {
        0 -> "ясно"
        1, 2 -> "мінлива хмарність"
        3 -> "хмарно"
        45, 48 -> "туман"
        51, 53, 55, 56, 57 -> "мряка"
        61, 63, 65, 66, 67, 80, 81, 82 -> "дощ"
        71, 73, 75, 77, 85, 86 -> "сніг"
        95, 96, 99 -> "гроза"
        else -> throw JSONException("Unknown weather code")
    }
}

data class Recommendation(val weather: Weather, val items: List<WardrobeItem>, val reasons: List<String>)

class ApiFailure(val code: String) : Exception(code)

internal interface WardrobeRoutes {
    @GET("locations")
    fun locations(@Query("query") query: String): Call<ResponseBody>

    @GET("weather")
    fun weather(
        @Query("name") name: String,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double
    ): Call<ResponseBody>

    @POST("recommendations")
    fun recommend(@Body body: RequestBody): Call<ResponseBody>
}

class WardrobeApi(baseUrl: String) {
    private val routes = baseUrl.takeIf(String::isNotBlank)?.let {
        val client = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .callTimeout(34, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
        Retrofit.Builder().baseUrl(it).client(client).build().create(WardrobeRoutes::class.java)
    }

    fun search(query: String): List<Location> {
        val body = execute(requireRoutes().locations(query))
        val array = JSONArray(body)
        return List(array.length()) { index ->
            val row = array.getJSONObject(index)
            val latitude = row.number("latitude").toDouble()
            val longitude = row.number("longitude").toDouble()
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) throw JSONException("Invalid coordinates")
            Location(row.requiredText("name"), latitude, longitude, row.optionalText("region"), row.optionalText("country"))
        }
    }

    fun weather(location: Location): Weather =
        parseWeather(JSONObject(execute(requireRoutes().weather(location.name, location.latitude, location.longitude))))

    fun recommend(location: Location, purpose: String, items: List<WardrobeItem>, excludedItemId: String?): Recommendation {
        val wardrobe = JSONArray()
        items.forEach { item ->
            wardrobe.put(JSONObject().put("id", item.id).put("category", item.category.code)
                .put("color", item.color).put("warmth", item.warmth.code).put("use", item.use))
        }
        val body = JSONObject().put("location", location.toJson()).put("purpose", purpose).put("wardrobe", wardrobe)
        if (excludedItemId != null) body.put("excluded_item_id", excludedItemId)
        return parseRecommendation(execute(requireRoutes().recommend(body.toString().toRequestBody(JSON))), items, excludedItemId)
    }

    private fun requireRoutes() = routes ?: throw ApiFailure("backend_not_configured")

    private fun execute(call: Call<ResponseBody>): String {
        try {
            val response = call.execute()
            if (!response.isSuccessful) {
                val error = response.errorBody()?.use { it.string() }.orEmpty()
                val code = runCatching { JSONObject(error).requiredText("code") }.getOrDefault("backend_error")
                throw ApiFailure(code)
            }
            return response.body()?.use { it.string() } ?: throw JSONException("Missing response")
        } catch (_: IOException) {
            throw ApiFailure("network_unavailable")
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private val LOCAL_TIME = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}""")
        private val KNOWN_REASONS = setOf("weather", "purpose", "color", "layering", "trend")

        internal fun parseRecommendation(json: String, items: List<WardrobeItem>, excludedItemId: String? = null): Recommendation {
            val response = JSONObject(json)
            val weather = parseWeather(response.getJSONObject("weather"))
            val ids = response.strings("item_ids")
            if (excludedItemId != null && excludedItemId in ids) throw JSONException("Excluded outfit item")
            val reasons = response.strings("reason_codes")
            if (ids.size != ids.toSet().size || reasons.size != reasons.toSet().size || !KNOWN_REASONS.containsAll(reasons)) {
                throw JSONException("Invalid outfit IDs or reasons")
            }
            when (response.requiredText("status")) {
                "success" -> if (ids.isEmpty() || ids.size > 8 || reasons.isEmpty()) throw JSONException("Empty outfit")
                "no_suitable_outfit" -> if (ids.isNotEmpty() || reasons.isNotEmpty()) throw JSONException("Invalid empty outfit")
                else -> throw JSONException("Unknown outfit status")
            }
            val byId = items.associateBy(WardrobeItem::id)
            val selected = ids.map { byId[it] ?: throw JSONException("Unknown outfit item") }
            if (selected.isNotEmpty()) {
                val categories = selected.map(WardrobeItem::category)
                val base = categories.toSet() - setOf(Category.SHOES, Category.OUTERWEAR, Category.ACCESSORY)
                if (categories.size != categories.distinct().size || Category.SHOES !in categories ||
                    base !in setOf(setOf(Category.TOP, Category.BOTTOM), setOf(Category.ONE_PIECE))
                ) throw JSONException("Incomplete outfit")
            }
            return Recommendation(weather, selected, reasons)
        }

        private fun parseWeather(response: JSONObject): Weather {
            val time = response.requiredText("local_time")
            val temperature = response.number("temperature_c").toDouble()
            if (response.requiredText("source") != "Open-Meteo" || !LOCAL_TIME.matches(time) || temperature !in -100.0..70.0) {
                throw JSONException("Invalid weather")
            }
            val rawCode = response.number("weather_code")
            val code = rawCode.toInt()
            if (rawCode.toDouble() != code.toDouble()) throw JSONException("Invalid weather code")
            val weather = Weather(response.requiredText("place"), time, temperature, code)
            weather.condition
            return weather
        }

        private fun JSONObject.requiredText(key: String): String =
            (get(key) as? String)?.takeIf(String::isNotBlank) ?: throw JSONException("Invalid field")

        private fun JSONObject.optionalText(key: String): String? =
            if (isNull(key)) null else requiredText(key)

        private fun JSONObject.number(key: String): Number =
            get(key) as? Number ?: throw JSONException("Invalid numeric field")

        private fun JSONObject.strings(key: String): List<String> {
            val array = getJSONArray(key)
            return List(array.length()) { index -> array.get(index) as? String ?: throw JSONException("Invalid list") }
        }
    }
}
