package com.example.anatolii

import kotlinx.coroutines.delay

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
        if (occasion.length > 80 || occasion.count(Char::isLetter) < 2) {
            throw RecommendationFailure(RecommendationError.INVALID_PURPOSE)
        }
        if (items.isEmpty()) throw RecommendationFailure(RecommendationError.EMPTY_WARDROBE)
        return RecommendationRequest(city, occasion, items.toList(), excludedItemId)
    }

    suspend fun checkBackend() = retryBackendRead(3) { repository.checkBackend() }

    suspend operator fun invoke(
        request: RecommendationRequest,
        onConnecting: (Boolean) -> Unit = {}
    ): Recommendation {
        onConnecting(true)
        checkBackend()
        onConnecting(false)
        return try {
            repository.recommend(request)
        } catch (failure: RecommendationFailure) {
            if (!failure.connectionFailedBeforeSend) throw failure
            // A failure after sending the POST could already have triggered an AI request.
            onConnecting(true)
            delay(650)
            repository.checkBackend()
            onConnecting(false)
            repository.recommend(request)
        }
    }
}
