package com.example.anatolii

internal class FakeRecommendationRepository : RecommendationRepository {
    private val lviv = Location("Львів", 49.84, 24.03, "Львівська область", "Україна")
    private val errorCity = lviv.copy(name = "Тестова помилка")

    override suspend fun checkBackend() = Unit

    override suspend fun search(query: String): List<Location> = listOf(lviv, errorCity).filter {
        it.name.contains(query.trim(), ignoreCase = true) ||
            (it == lviv && "Lviv".contains(query.trim(), ignoreCase = true))
    }

    override suspend fun weather(location: Location): Weather =
        Weather(location.name, "2026-12-15T10:00", 8.0, 3, source = WeatherSource.FAKE)

    override suspend fun recommend(request: RecommendationRequest): Recommendation {
        if (request.location == errorCity) throw RecommendationFailure(RecommendationError.AI_UNAVAILABLE)
        val available = request.items.filterNot { it.id == request.excludedItemId }
        val top = available.firstOrNull { it.category == Category.TOP }
        val bottom = available.firstOrNull { it.category == Category.BOTTOM }
        val base = if (top != null && bottom != null) listOf(top, bottom)
            else listOfNotNull(available.firstOrNull { it.category == Category.ONE_PIECE })
        val shoes = available.firstOrNull { it.category == Category.SHOES }
        val outfit = if (base.isNotEmpty() && shoes != null) base + shoes else emptyList()
        return Recommendation(weather(request.location), outfit, if (outfit.isEmpty()) emptyList() else listOf("weather"))
    }
}
