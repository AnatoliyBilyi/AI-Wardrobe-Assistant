package com.example.anatolii

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test fun catalogHasDistinctValidUkrainianTemplatesForEveryGroup() {
        val drafts = WardrobeCatalog.groups.values.flatten()
        assertEquals(CatalogGroup.entries.toSet(), WardrobeCatalog.groups.keys)
        assertEquals(drafts.size, drafts.map { catalogKey(it.name) }.toSet().size)
        assertEquals(120, drafts.size)
        WardrobeCatalog.groups.forEach { (group, templates) ->
            assertTrue(templates.isNotEmpty())
            assertTrue(group.label.any { it in 'а'..'я' })
            templates.forEach {
                assertEquals(group.category, it.category)
                assertTrue(it.toItem("fixture") != null)
                assertTrue(it.use.startsWith(it.name))
                assertFalse(Regex("[A-Za-z]").containsMatchIn(it.name + it.color + it.use))
            }
        }
    }

    @Test fun duplicateCatalogMatchingIgnoresCaseAndExtraSpaces() {
        val draft = WardrobeCatalog.groups.getValue(CatalogGroup.OUTERWEAR).first()
        val saved = requireNotNull(draft.toItem("fixture"))
        assertTrue(draft.matchesCatalogItem(saved.copy(name = " ПУХОВА   КУРТКА ", color = " чорний ")))
        assertFalse(draft.matchesCatalogItem(saved.copy(color = "синій")))
        val hat = WardrobeCatalog.groups.getValue(CatalogGroup.HEADWEAR).first()
        assertTrue(hat.matchesCatalogItem(requireNotNull(hat.copy(name = "В'язана шапка").toItem("hat"))))
    }

    @Test fun examplesFormAnEditableWardrobeSubsetWithDistinctIds() {
        val examples = WardrobeCatalog.examples
        val catalog = WardrobeCatalog.groups.values.flatten()
        assertEquals(18, examples.size)
        assertEquals(examples.size, examples.map(WardrobeItem::id).toSet().size)
        assertEquals(
            setOf(Category.TOP, Category.BOTTOM, Category.OUTERWEAR, Category.SHOES, Category.ACCESSORY),
            examples.map(WardrobeItem::category).toSet()
        )
        assertTrue(examples.all { item -> item.isExample && catalog.count { it.matchesCatalogItem(item) } == 1 })
    }
}
