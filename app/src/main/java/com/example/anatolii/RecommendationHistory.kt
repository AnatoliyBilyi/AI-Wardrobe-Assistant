package com.example.anatolii

import org.json.JSONArray
import org.json.JSONObject

data class RecommendationHistory(
    val requestId: String,
    val createdAt: Long,
    val city: String,
    val purpose: String,
    val excludedItemId: String?,
    val snapshot: RecommendationSnapshot
)

data class RecommendationSnapshot(
    val weather: Weather,
    val weatherCondition: String,
    val items: List<WardrobeItem>,
    val reasonCodes: List<String>,
    val explanations: List<String>
) {
    internal fun toJson(): JSONObject = JSONObject()
        .put("weather", JSONObject()
            .put("place", weather.place)
            .put("localTime", weather.localTime)
            .put("temperature", weather.temperature)
            .put("code", weather.code)
            .put("source", weather.source.label)
            .put("stale", weather.stale)
            .put("condition", weatherCondition))
        .put("items", JSONArray(items.map { item ->
            JSONObject()
                .put("id", item.id)
                .put("name", item.name)
                .put("category", item.category.name)
                .put("color", item.color)
                .put("warmth", item.warmth.name)
                .put("use", item.use ?: JSONObject.NULL)
        }))
        .put("reasonCodes", JSONArray(reasonCodes))
        .put("explanations", JSONArray(explanations))

    companion object {
        internal fun fromResult(result: Recommendation): RecommendationSnapshot? {
            if (result.items.isEmpty()) return null
            return RecommendationSnapshot(
                result.weather, result.weather.condition, result.items.toList(),
                result.reasons.toList(), result.reasons.map(::reasonLabel)
            )
        }

        internal fun fromJson(value: String): RecommendationSnapshot {
            val data = JSONObject(value)
            val weather = data.getJSONObject("weather")
            val items = data.getJSONArray("items")
            val codes = data.getJSONArray("reasonCodes")
            val explanations = data.getJSONArray("explanations")
            return RecommendationSnapshot(
                Weather(weather.getString("place"), weather.getString("localTime"),
                    weather.getDouble("temperature"), weather.getInt("code"),
                    WeatherSource.fromLabel(weather.optString("source", WeatherSource.OPEN_METEO.label))
                        ?: throw org.json.JSONException("Unknown weather source"),
                    weather.optBoolean("stale", false)),
                weather.getString("condition"),
                List(items.length()) { index ->
                    val item = items.getJSONObject(index)
                    WardrobeItem(
                        item.getString("id"), item.getString("name"), Category.valueOf(item.getString("category")),
                        item.getString("color"), Warmth.valueOf(item.getString("warmth")),
                        if (item.isNull("use")) null else item.getString("use")
                    )
                },
                List(codes.length(), codes::getString),
                List(explanations.length(), explanations::getString)
            )
        }
    }
}

internal fun reasonLabel(code: String): String = when (code) {
    "weather" -> "Враховано погоду"
    "purpose" -> "Враховано мету"
    "color" -> "Поєднання кольорів"
    "layering" -> "Багатошаровість"
    "trend" -> "Сезонний орієнтир"
    else -> code
}
