package com.example.anatolii

internal fun bindRecommendationRepository(
    mode: String = BuildConfig.RECOMMENDATION_MODE,
    real: () -> RecommendationRepository
): RecommendationBinding = when (mode) {
    "real" -> RecommendationBinding(real())
    "fake" -> RecommendationBinding(FakeRecommendationRepository(), saveHistory = false, usesBackend = false)
    else -> error("Unknown Debug recommendation mode")
}
