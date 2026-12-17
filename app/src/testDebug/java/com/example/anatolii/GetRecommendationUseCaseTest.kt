package com.example.anatolii

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GetRecommendationUseCaseTest {
    private val city = Location("Lviv", 49.84, 24.03, null, null)
    private val shoes = WardrobeItem("boots", "Boots", Category.SHOES, "black", Warmth.WARM, null)
    private val healthFailures = ArrayDeque<RecommendationFailure>()
    private val requestFailures = ArrayDeque<RecommendationFailure>()
    private val commands = mutableListOf<String>()
    private val repository = object : RecommendationRepository {
        override suspend fun checkBackend() {
            commands.add("health")
            healthFailures.removeFirstOrNull()?.let { throw it }
        }
        override suspend fun search(query: String): List<Location> = error("Unexpected search")
        override suspend fun weather(location: Location): Weather = error("Unexpected forecast lookup")
        override suspend fun recommend(request: RecommendationRequest): Recommendation {
            commands.add("recommend:${request.excludedItemId}")
            requestFailures.removeFirstOrNull()?.let { throw it }
            lastRequest = request
            return Recommendation(Weather(request.location.name, "2026-12-15T10:00", 8.0, 3), emptyList(), emptyList())
        }
    }
    private var lastRequest: RecommendationRequest? = null
    private val useCase = GetRecommendationUseCase(repository)

    @Test fun preparesAndExecutesRequestWithTrimmedPurposeAndExclusion() = runBlocking {
        val items = mutableListOf(shoes)
        val request = useCase.prepare(city, Purpose.OTHER, "  Walk  ", items, shoes.id)
        items.clear()
        val result = useCase(request)

        assertEquals(RecommendationRequest(city, "Walk", listOf(shoes), shoes.id), lastRequest)
        assertEquals(city.name, result.weather.place)
        assertEquals(listOf("health", "recommend:boots"), commands)
    }

    @Test fun invalidInputsKeepTheirOwnCategoriesBeforeRepositoryAccess() {
        val missingCity = assertThrows(RecommendationFailure::class.java) {
            useCase.prepare(null, Purpose.WORK, "", listOf(shoes), null)
        }
        val invalidPurpose = assertThrows(RecommendationFailure::class.java) {
            useCase.prepare(city, Purpose.OTHER, "  ", listOf(shoes), null)
        }
        val noItems = assertThrows(RecommendationFailure::class.java) {
            useCase.prepare(city, Purpose.WORK, "", emptyList(), null)
        }

        assertEquals(RecommendationError.MISSING_LOCATION, missingCity.error)
        assertEquals(RecommendationError.INVALID_PURPOSE, invalidPurpose.error)
        assertEquals(RecommendationError.EMPTY_WARDROBE, noItems.error)
        org.junit.Assert.assertNull(lastRequest)
    }

    @Test fun waitsForBackendAndLimitsReadinessAttempts() = runBlocking {
        healthFailures.add(RecommendationFailure(RecommendationError.NETWORK_UNAVAILABLE))
        healthFailures.add(RecommendationFailure(RecommendationError.BACKEND_UNAVAILABLE))
        val states = mutableListOf<Boolean>()
        val request = RecommendationRequest(city, "Walk", listOf(shoes), shoes.id)
        useCase(request, states::add)

        assertEquals(listOf(true, false), states)
        assertEquals(listOf("health", "health", "health", "recommend:boots"), commands)

        commands.clear()
        repeat(4) { healthFailures.add(RecommendationFailure(RecommendationError.BACKEND_UNAVAILABLE)) }
        val failure = runCatching { useCase(request) }.exceptionOrNull() as RecommendationFailure
        assertEquals(RecommendationError.BACKEND_UNAVAILABLE, failure.error)
        assertEquals(listOf("health", "health", "health"), commands)
    }

    @Test fun retriesPostOnceOnlyIfConnectionFailedBeforeSending() = runBlocking {
        repeat(2) {
            requestFailures.add(RecommendationFailure(RecommendationError.NETWORK_UNAVAILABLE, true))
        }
        val request = RecommendationRequest(city, "Walk", listOf(shoes), shoes.id)
        val states = mutableListOf<Boolean>()
        val failure = runCatching { useCase(request, states::add) }.exceptionOrNull() as RecommendationFailure

        assertEquals(RecommendationError.NETWORK_UNAVAILABLE, failure.error)
        assertEquals(listOf(true, false, true, false), states)
        assertEquals(listOf("health", "recommend:boots", "health", "recommend:boots"), commands)
    }

    @Test fun doesNotReplayAmbiguousTransportOrProviderFailures() = runBlocking {
        val request = RecommendationRequest(city, "Walk", listOf(shoes), null)
        for (error in listOf(RecommendationError.NETWORK_UNAVAILABLE,
            RecommendationError.WEATHER_UNAVAILABLE, RecommendationError.AI_UNAVAILABLE)) {
            commands.clear()
            requestFailures.add(RecommendationFailure(error))
            val failure = runCatching { useCase(request) }.exceptionOrNull() as RecommendationFailure
            assertEquals(error, failure.error)
            assertEquals(listOf("health", "recommend:null"), commands)
        }
    }
}
