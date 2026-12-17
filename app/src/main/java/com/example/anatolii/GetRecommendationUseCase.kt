package com.example.anatolii

internal class GetRecommendationUseCase(private val repository: RecommendationRepository) {
    fun prepare(
        location: Location?,
        purpose: Purpose,
        customPurpose: String,
        items: List<WardrobeItem>,
        excludedItemId: String?
    ): RecommendationRequest {
        val city = location ?: throw RecommendationFailure(RecommendationError.MISSING_LOCATION)
        val occasion = if (purpose == Purpose.OTHER) customPurpose.trim() else purpose.label
        if (occasion.length !in 1..80) throw RecommendationFailure(RecommendationError.INVALID_PURPOSE)
        if (items.isEmpty()) throw RecommendationFailure(RecommendationError.EMPTY_WARDROBE)
        return RecommendationRequest(city, occasion, items.toList(), excludedItemId)
    }

    suspend operator fun invoke(request: RecommendationRequest): Recommendation = repository.recommend(request)
}
