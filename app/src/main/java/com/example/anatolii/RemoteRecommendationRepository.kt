package com.example.anatolii

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

internal class RemoteRecommendationRepository(private val api: WardrobeApi) : RecommendationRepository {
    override suspend fun checkBackend() = read { api.checkBackend() }

    override suspend fun search(query: String): List<Location> = read {
        RecommendationMapper.parseLocations(retryBackendRead(2) { api.search(query) })
    }

    override suspend fun weather(location: Location): Weather = read {
        RecommendationMapper.parseWeather(JSONObject(retryBackendRead(2) { api.weather(location) }))
    }

    override suspend fun recommend(request: RecommendationRequest): Recommendation = read {
        val response = api.recommend(RecommendationMapper.encodeRequest(request))
        RecommendationMapper.parseRecommendation(response, request.items, request.excludedItemId)
    }

    private suspend fun <T> read(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        try {
            action()
        } catch (_: JSONException) {
            throw RecommendationFailure(RecommendationError.INVALID_RESPONSE)
        }
    }
}
