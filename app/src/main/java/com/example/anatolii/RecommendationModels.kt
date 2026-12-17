package com.example.anatolii

data class Location(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val region: String?,
    val country: String?
) {
    val label: String get() = listOfNotNull(name, region, country).distinct().joinToString(", ")
}

data class Weather(
    val place: String,
    val localTime: String,
    val temperature: Double,
    val code: Int
) {
    val condition: String get() = checkNotNull(weatherCondition(code))
}

internal fun weatherCondition(code: Int): String? = when (code) {
    0 -> "ясно"
    1, 2 -> "мінлива хмарність"
    3 -> "хмарно"
    45, 48 -> "туман"
    51, 53, 55, 56, 57 -> "мряка"
    61, 63, 65, 66, 67, 80, 81, 82 -> "дощ"
    71, 73, 75, 77, 85, 86 -> "сніг"
    95, 96, 99 -> "гроза"
    else -> null
}

data class Recommendation(val weather: Weather, val items: List<WardrobeItem>, val reasons: List<String>)

data class RecommendationRequest(
    val location: Location,
    val purpose: String,
    val items: List<WardrobeItem>,
    val excludedItemId: String?
)

enum class RecommendationError {
    MISSING_LOCATION, INVALID_PURPOSE, EMPTY_WARDROBE,
    DEVICE_OFFLINE, NETWORK_UNAVAILABLE, BACKEND_NOT_CONFIGURED, INVALID_INPUT, WEATHER_UNAVAILABLE,
    WEATHER_INVALID_RESPONSE, AI_UNAVAILABLE, AI_INVALID_RESPONSE, BACKEND_UNAVAILABLE,
    BACKEND_ERROR, INVALID_RESPONSE
}

class RecommendationFailure(
    val error: RecommendationError,
    internal val connectionFailedBeforeSend: Boolean = false
) : Exception()
