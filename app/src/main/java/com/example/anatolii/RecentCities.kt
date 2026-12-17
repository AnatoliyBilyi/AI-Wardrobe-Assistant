package com.example.anatolii

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal class RecentCities(private val preferences: SharedPreferences) {
    fun read(): List<Location> {
        val rows = try {
            JSONArray(preferences.getString(KEY, "[]"))
        } catch (_: JSONException) {
            return emptyList()
        }
        return (0 until rows.length()).asSequence()
            .mapNotNull { rows.optJSONObject(it)?.toLocation() }
            .distinctBy { it.latitude to it.longitude }
            .take(MAX_CITIES)
            .toList()
    }

    fun remember(city: Location): List<Location> {
        val cities = (listOf(city) + read()).distinctBy { it.latitude to it.longitude }.take(MAX_CITIES)
        val rows = JSONArray(cities.map {
            JSONObject()
                .put("name", it.name)
                .put("latitude", it.latitude)
                .put("longitude", it.longitude)
                .put("region", it.region)
                .put("country", it.country)
        })
        preferences.edit().putString(KEY, rows.toString()).apply()
        return cities
    }

    fun clear() = preferences.edit().remove(KEY).apply()

    private fun JSONObject.toLocation(): Location? {
        val name = optString("name")
        val latitude = optDouble("latitude")
        val longitude = optDouble("longitude")
        if (name.isBlank() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return Location(name, latitude, longitude, optString("region").ifBlank { null },
            optString("country").ifBlank { null })
    }

    private companion object {
        const val KEY = "cities"
        const val MAX_CITIES = 3
    }
}
