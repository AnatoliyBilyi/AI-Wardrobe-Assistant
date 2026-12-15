package com.example.anatolii

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WardrobeDraftTest {
    @Test fun rejectsBlankOrTooLongFields() {
        assertNull(ItemDraft(name = "  ", color = "чорний").toItem("item-a"))
        assertNull(ItemDraft(name = "Куртка", color = " ").toItem("item-a"))
        assertNull(ItemDraft(name = "Куртка", color = "а".repeat(81)).toItem("item-a"))
    }

    @Test fun trimsFieldsAndPreservesEditingId() {
        val item = ItemDraft(" Куртка ", Category.OUTERWEAR, " зелений ", Warmth.WARM, " ").toItem("item-a")
        assertEquals(WardrobeItem("item-a", "Куртка", Category.OUTERWEAR, "зелений", Warmth.WARM, null), item)
    }
}
