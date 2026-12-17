package com.example.anatolii

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WardrobeCardDetailsTest {
    @Test fun catalogHeadwearDoesNotRepeatTheNameInItsPurpose() {
        val cap = WardrobeCatalog.examples.first { it.name == "Бавовняна кепка" }
        val details = cap.cardDetails()
        assertEquals("🧢 Головний убір", details.category)
        assertEquals("літо", details.season)
        assertEquals("прогулянка", details.purpose)
    }

    @Test fun olderNotesKeepWeatherAndOccasionSeparateFromExplicitSeasons() {
        val item = WardrobeItem("old", "Плащ", Category.OUTERWEAR, "Сірий", Warmth.MEDIUM,
            "Весна й осінь, дощ; прогулянка")
        val details = item.cardDetails()
        assertEquals("🧥 Верхній одяг", details.category)
        assertEquals("Весна й осінь", details.season)
        assertEquals("дощ, прогулянка", details.purpose)
    }

    @Test fun absentDetailsStayUnspecifiedAndFreeTextIsPreserved() {
        val item = WardrobeItem("old", "Шарф", Category.ACCESSORY, "Синій", Warmth.WARM, null)
        assertEquals("🎒 Аксесуар", item.cardDetails().category)
        assertNull(item.cardDetails().season)
        assertNull(item.cardDetails().purpose)
        val dressedUp = item.copy(use = "для вечірньої зустрічі взимку").cardDetails()
        assertNull(dressedUp.season)
        assertEquals("для вечірньої зустрічі взимку", dressedUp.purpose)
    }
}
