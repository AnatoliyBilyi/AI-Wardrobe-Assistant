package com.example.anatolii

interface RecommendationRepository {
    suspend fun checkBackend()
    suspend fun search(query: String): List<Location>
    suspend fun weather(location: Location): Weather
    suspend fun recommend(request: RecommendationRequest): Recommendation
}
