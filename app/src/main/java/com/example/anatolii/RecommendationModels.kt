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

enum class WeatherSource(val label: String) {
    OPEN_METEO("Open-Meteo"), WEATHER_API("WeatherAPI.com"), FAKE("Демо-дані");

    companion object {
        fun fromLabel(value: String): WeatherSource? = entries.firstOrNull { it.label == value }
    }
}

data class Weather(
    val place: String,
    val localTime: String,
    val temperature: Double,
    val code: Int,
    val source: WeatherSource = WeatherSource.OPEN_METEO,
    val stale: Boolean = false,
    val feelsLike: Double? = null,
    val windKph: Double? = null,
    val precipitationMm: Double? = null,
    val timeZone: String? = null
) {
    val condition: String get() = checkNotNull(weatherCondition(code))
    val sourceLabel: String get() = if (stale) "${source.label} · з кешу" else source.label
    val updatedLabel: String
        get() = "Оновлено ${localTime.replace('T', ' ')} (${timeZone ?: "місцевий час"})"
}

internal fun weatherCondition(code: Int): String? = when (code) {
    0 -> "ясно"
    1, 2 -> "мінлива хмарність"
    3 -> "хмарно"
    4 -> "дим або смог"
    5 -> "імла"
    6, 7 -> "пил у повітрі"
    9 -> "пилова буря"
    17 -> "можлива гроза"
    45, 48 -> "туман"
    51, 53, 55 -> "мряка"
    56, 57 -> "крижана мряка"
    61, 63, 65, 80, 81, 82 -> "дощ"
    66, 67 -> "крижаний дощ"
    68, 69 -> "дощ зі снігом"
    71, 73, 75, 77, 85, 86 -> "сніг"
    79, 87, 88 -> "крупа або дрібний град"
    95, 96, 99 -> "гроза"
    else -> null
}

data class OutfitComfort(val issues: List<String>, val adjusted: Boolean, val styleTradeoff: Boolean = false)

data class ForecastInfo(val mode: String, val signals: List<String>)

data class Recommendation(
    val weather: Weather,
    val items: List<WardrobeItem>,
    val reasons: List<String>,
    val comfort: OutfitComfort? = null,
    val forecast: ForecastInfo? = null
)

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
