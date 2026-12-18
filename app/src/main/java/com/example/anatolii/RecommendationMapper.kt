package com.example.anatolii

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal object RecommendationMapper {
    fun parseLocations(body: String): List<Location> {
        val array = JSONArray(body)
        return List(array.length()) { index ->
            val row = array.getJSONObject(index)
            val latitude = row.number("latitude").toDouble()
            val longitude = row.number("longitude").toDouble()
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) throw JSONException("Invalid coordinates")
            Location(row.requiredText("name"), latitude, longitude, row.optionalText("region"), row.optionalText("country"))
        }
    }

    fun encodeRequest(request: RecommendationRequest): JSONObject {
        val wardrobe = JSONArray()
        request.items.forEach { item ->
            val description = item.use?.let { if (it.startsWith(item.name)) it else "${item.name} · $it" }
                ?: item.name
            wardrobe.put(JSONObject().put("id", item.id).put("category", item.category.code)
                .put("color", item.color).put("warmth", item.warmth.code).put("use", description.take(80)))
        }
        val location = JSONObject().put("name", request.location.name)
            .put("latitude", request.location.latitude).put("longitude", request.location.longitude)
            .put("region", request.location.region).put("country", request.location.country)
        val body = JSONObject().put("location", location).put("purpose", request.purpose).put("wardrobe", wardrobe)
        request.excludedItemId?.let { body.put("excluded_item_id", it) }
        return body
    }

    fun errorCode(body: String): String? = try {
        JSONObject(body).requiredText("code")
    } catch (_: JSONException) {
        null
    }

    private val LOCAL_TIME = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}""")
    private val KNOWN_REASONS = setOf("weather", "purpose", "color", "layering", "trend")

    fun parseRecommendation(json: String, items: List<WardrobeItem>, excludedItemId: String? = null): Recommendation {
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
        return Recommendation(
            weather, selected, reasons, parseComfort(response.optJSONObject("comfort")),
            parseForecast(response.optJSONObject("forecast"))
        )
    }

    fun parseWeather(response: JSONObject): Weather {
        val time = response.requiredText("local_time")
        val temperature = response.number("temperature_c").toDouble()
        val source = WeatherSource.fromLabel(response.requiredText("source")) ?: throw JSONException("Unknown weather source")
        if (!LOCAL_TIME.matches(time) || temperature !in -100.0..70.0) {
            throw JSONException("Invalid weather")
        }
        val rawCode = response.number("weather_code")
        val code = rawCode.toInt()
        if (rawCode.toDouble() != code.toDouble()) throw JSONException("Invalid weather code")
        if (weatherCondition(code) == null) throw JSONException("Unknown weather code")
        val stale = if (response.has("stale")) response.get("stale") as? Boolean
            ?: throw JSONException("Invalid weather freshness") else false
        return Weather(
            response.requiredText("place"), time, temperature, code, source, stale,
            response.optionalNumber("feels_like_c"), response.optionalNumber("wind_kph"),
            response.optionalNumber("precip_mm"), response.optionalText("time_zone")
        )
    }

    fun parseComfort(value: JSONObject?): OutfitComfort? = value?.let {
        OutfitComfort(it.strings("issues"), it.getBoolean("adjusted"), it.optBoolean("style_tradeoff"))
    }

    fun parseForecast(value: JSONObject?): ForecastInfo? = value?.let {
        val mode = it.requiredText("mode")
        if (mode != "forecast" && mode != "current_only") throw JSONException("Unknown forecast mode")
        ForecastInfo(mode, it.strings("signals"))
    }

    private fun JSONObject.optionalNumber(key: String): Double? = if (isNull(key)) null else number(key).toDouble()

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
