package io.github.xororz.localdream.ui.screens.historyfilter

import io.github.xororz.localdream.data.DeviceFilter
import io.github.xororz.localdream.data.FavoriteFilter
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryFilterRulesTest {
    @Test
    fun toggleFilterValue_addsValueWhenUnselectedAndRemovesItWhenSelected() {
        val added = toggleFilterValue(null, GenerationMode.TXT2IMG)
        assertEquals(setOf(GenerationMode.TXT2IMG), added)

        val both = toggleFilterValue(added, GenerationMode.IMG2IMG)
        assertEquals(setOf(GenerationMode.TXT2IMG, GenerationMode.IMG2IMG), both)

        val remaining = toggleFilterValue(both, GenerationMode.TXT2IMG)
        assertEquals(setOf(GenerationMode.IMG2IMG), remaining)

        assertNull(toggleFilterValue(remaining, GenerationMode.IMG2IMG))
    }

    @Test
    fun toggleFilterValue_collapsesEmptySelectionToNullForDevicesAndFavorites() {
        val devices = toggleFilterValue(null, DeviceFilter.NPU)
        assertEquals(setOf(DeviceFilter.NPU), devices)
        assertNull(toggleFilterValue(devices, DeviceFilter.NPU))

        val favorites = toggleFilterValue(setOf(FavoriteFilter.FAVORITE), FavoriteFilter.NOT_FAVORITE)
        assertEquals(setOf(FavoriteFilter.FAVORITE, FavoriteFilter.NOT_FAVORITE), favorites)
        assertEquals(
            setOf(FavoriteFilter.NOT_FAVORITE),
            toggleFilterValue(favorites, FavoriteFilter.FAVORITE),
        )
        assertNull(toggleFilterValue(setOf(FavoriteFilter.NOT_FAVORITE), FavoriteFilter.NOT_FAVORITE))
    }

    @Test
    fun pickerInitialSelection_defaultsToAllItemsAndKeepsExplicitOverride() {
        val allItems = listOf("model_a", "model_b")
        assertEquals(setOf("model_a", "model_b"), pickerInitialSelection(null, allItems))
        assertEquals(setOf("model_a"), pickerInitialSelection(setOf("model_a"), allItems))
        assertEquals(emptySet<String>(), pickerInitialSelection(emptySet(), allItems))
    }

    @Test
    fun pickerSelectionOverride_returnsNullForAllOrEmptySelection() {
        assertNull(pickerSelectionOverride(setOf("512x512", "1024x1024"), 2))
        assertNull(pickerSelectionOverride(emptySet(), 2))
        assertNull(pickerSelectionOverride(emptySet(), 0))
        assertEquals(setOf("512x512"), pickerSelectionOverride(setOf("512x512"), 2))
    }

    @Test
    fun resetDraft_preservesOnlyModelIdsWhenRequested() {
        val current = HistoryFilter(
            modelIds = setOf("model_a"),
            modes = setOf(GenerationMode.TXT2IMG),
            from = 100L,
            to = 200L,
            sizes = setOf("512x512"),
            schedulers = setOf("euler"),
            devices = setOf(DeviceFilter.NPU),
            promptSubstring = "cat",
            favorites = setOf(FavoriteFilter.FAVORITE),
            descending = false,
        )
        assertEquals(HistoryFilter(modelIds = setOf("model_a")), resetDraft(current, preserveModelIds = true))
        assertEquals(HistoryFilter(), resetDraft(current, preserveModelIds = false))
        assertEquals(HistoryFilter(), resetDraft(HistoryFilter(), preserveModelIds = true))
    }

    @Test
    fun isEveryItemSelected_requiresNonEmptyItemsAndMatchingCount() {
        val allItems = listOf("a", "b")
        assertFalse(isEveryItemSelected(emptySet(), emptyList()))
        assertFalse(isEveryItemSelected(emptySet(), allItems))
        assertFalse(isEveryItemSelected(setOf("a"), allItems))
        assertTrue(isEveryItemSelected(setOf("a", "b"), allItems))
    }

    @Test
    fun toggleAllItems_selectsEveryItemThenClears() {
        val allItems = listOf("a", "b")
        assertEquals(setOf("a", "b"), toggleAllItems(setOf("a"), allItems))
        assertEquals(setOf("a", "b"), toggleAllItems(emptySet(), allItems))
        assertEquals(emptySet<String>(), toggleAllItems(setOf("a", "b"), allItems))
        assertEquals(emptySet<String>(), toggleAllItems(emptySet(), emptyList()))
    }

    @Test
    fun togglePickerItem_togglesSingleItem() {
        assertEquals(setOf("a"), togglePickerItem(emptySet(), "a"))
        assertEquals(setOf("a", "b"), togglePickerItem(setOf("a"), "b"))
        assertEquals(setOf("b"), togglePickerItem(setOf("a", "b"), "a"))
        assertEquals(emptySet<String>(), togglePickerItem(setOf("a"), "a"))
    }

    @Test
    fun dateRangeEndOfDayMillis_extendsEndDateToLastMillisecond() {
        assertNull(dateRangeEndOfDayMillis(null))
        assertEquals(86_399_999L, dateRangeEndOfDayMillis(0L))
        assertEquals(1_700_086_399_999L, dateRangeEndOfDayMillis(1_700_000_000_000L))
    }

    @Test
    fun formatDateRangeLabel_usesAnyLabelWhenBothBoundsMissing() {
        val label = formatDateRangeLabel(
            from = null,
            to = null,
            format = { error("formatter should not run") },
            anyLabel = "Any time",
        )
        assertEquals("Any time", label)
    }

    @Test
    fun formatDateRangeLabel_formatsPresentBoundsAndUsesDashForMissing() {
        val format: (Long) -> String = { "d$it" }
        assertEquals("d100 — d200", formatDateRangeLabel(100L, 200L, format, "Any time"))
        assertEquals("d100 — —", formatDateRangeLabel(100L, null, format, "Any time"))
        assertEquals("— — d200", formatDateRangeLabel(null, 200L, format, "Any time"))
    }

    @Test
    fun promptFilterValue_clearsBlankInputAndKeepsRawText() {
        assertNull(promptFilterValue(""))
        assertNull(promptFilterValue("   "))
        assertNull(promptFilterValue("\n\t"))
        assertEquals("cat", promptFilterValue("cat"))
        assertEquals(" cat ", promptFilterValue(" cat "))
    }
}
