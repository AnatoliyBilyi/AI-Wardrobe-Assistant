package com.example.anatolii

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GetRecommendationUseCaseTest {
    private val city = Location("Lviv", 49.84, 24.03, null, null)
    private val shoes = WardrobeItem("boots", "Boots", Category.SHOES, "black", Warmth.WARM, null)
    private val repository = object : RecommendationRepository {
        override suspend fun search(query: String): List<Location> = error("Unexpected search")
        override suspend fun weather(location: Location): Weather = error("Unexpected forecast lookup")
        override suspend fun recommend(request: RecommendationRequest): Recommendation {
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
}
