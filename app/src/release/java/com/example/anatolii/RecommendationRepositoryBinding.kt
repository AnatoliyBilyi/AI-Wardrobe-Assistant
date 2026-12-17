package com.example.anatolii

internal fun bindRecommendationRepository(real: () -> RecommendationRepository): RecommendationBinding =
    RecommendationBinding(real())
