package com.example.anatolii

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationModeTest {
    private val fake = FakeRecommendationRepository()
    private val wardrobe = listOf(
        item("top", Category.TOP), item("bottom", Category.BOTTOM),
        item("boots", Category.SHOES), item("sneakers", Category.SHOES)
    )

    @Test fun modeSelectsRepositoryAndControlsHistoryWrites() {
        val real = RemoteRecommendationRepository(WardrobeApi(null))
        val realBinding = bindRecommendationRepository("real") { real }
        val fakeBinding = bindRecommendationRepository("fake") { error("Fake must not create a remote client") }
        val buildBinding = bindRecommendationRepository { real }

        assertSame(real, realBinding.repository)
        assertTrue(realBinding.saveHistory)
        assertTrue(fakeBinding.repository is FakeRecommendationRepository)
        assertFalse(fakeBinding.saveHistory)
        assertEquals(BuildConfig.RECOMMENDATION_MODE == "real", buildBinding.saveHistory)
    }

    @Test fun fakeFindsCityAndReturnsDeterministicWeatherAndValidAlternate() = runBlocking {
        val city = fake.search("Lviv").single()
        val useCase = GetRecommendationUseCase(fake)
        val request = useCase.prepare(city, Purpose.WALK, "", wardrobe, null)
        val normal = useCase(request)
        val alternate = useCase(request.copy(excludedItemId = "boots"))

        assertEquals(fake.weather(city), normal.weather)
        assertEquals(listOf("top", "bottom", "boots"), normal.items.map { it.id })
        assertEquals(listOf("top", "bottom", "sneakers"), alternate.items.map { it.id })
        assertEquals(alternate, useCase(request.copy(excludedItemId = "boots")))
    }

    @Test fun fakeReturnsNoOutfitWithoutShoesAndOffersControlledFailure() = runBlocking {
        val city = fake.search("Lviv").single()
        val withoutShoes = fake.recommend(RecommendationRequest(city, "Walk", wardrobe.take(2), null))
        val errorCity = fake.search("помилка").single()
        val failure = runCatching {
            fake.recommend(RecommendationRequest(errorCity, "Walk", wardrobe, null))
        }.exceptionOrNull()

        assertTrue(withoutShoes.items.isEmpty())
        assertTrue(withoutShoes.reasons.isEmpty())
        assertEquals(RecommendationError.AI_UNAVAILABLE, (failure as? RecommendationFailure)?.error)
    }

    private fun item(id: String, category: Category) =
        WardrobeItem(id, id, category, "black", Warmth.WARM, null)
}
