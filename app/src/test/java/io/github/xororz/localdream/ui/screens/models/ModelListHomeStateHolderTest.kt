package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelListHomeStateHolderTest {
    private fun model(id: String) = Model(
        id = id,
        name = id,
        description = "",
        baseUrl = "",
        isDownloaded = true,
    )

    @Test
    fun firstLaunchConsumesOnceAndDismissStaysClosed() {
        val holder = ModelListHomeStateHolder(isFirstLaunch = true, savedPage = 0)

        assertFalse(holder.showHelpDialog)
        assertTrue(holder.consumeFirstLaunch())
        assertTrue(holder.showHelpDialog)

        holder.dismissHelp()
        assertFalse(holder.showHelpDialog)
        assertFalse(holder.consumeFirstLaunch())
        assertFalse(holder.showHelpDialog)
    }

    @Test
    fun nonFirstLaunchNeverRequestsFirstLaunchPersistence() {
        val holder = ModelListHomeStateHolder(isFirstLaunch = false, savedPage = 1)

        assertFalse(holder.consumeFirstLaunch())
        assertFalse(holder.showHelpDialog)

        holder.requestHelp()
        assertTrue(holder.showHelpDialog)
        holder.dismissHelp()
        assertFalse(holder.showHelpDialog)
    }

    @Test
    fun pageCountIsThreeTabsAndSavedPageIsClamped() {
        assertEquals(3, ModelListHomeStateHolder().pageCount)
        assertEquals(0, ModelListHomeStateHolder(savedPage = 0).initialPage)
        assertEquals(1, ModelListHomeStateHolder(savedPage = 1).initialPage)
        assertEquals(2, ModelListHomeStateHolder(savedPage = 2).initialPage)
        assertEquals(2, ModelListHomeStateHolder(savedPage = 99).initialPage)
        assertEquals(0, ModelListHomeStateHolder(savedPage = -4).initialPage)
    }

    @Test
    fun toggleSelectedPinsPinsEverySelectedIdInOrderThenExitsWithPersistedOrder() {
        val selection = ModelSelectionStateHolder(initialPinnedIds = emptyList())
        selection.enterSelection(model("first"))
        selection.toggleSelection(model("second"))
        val events = mutableListOf<String>()

        toggleSelectedPins(
            selection = selection,
            pin = { ids -> events += "pin:${ids.joinToString(",")}" },
            unpin = { ids -> events += "unpin:${ids.joinToString(",")}" },
            readPinned = {
                events += "read"
                listOf("second", "first")
            },
        )

        assertEquals(listOf("pin:first,second", "read"), events)
        assertEquals(listOf("second", "first"), selection.pinnedIds)
        assertFalse(selection.isSelectionMode)
        assertTrue(selection.selectedModels.isEmpty())
    }

    @Test
    fun toggleSelectedPinsUnpinsWhenEverySelectedModelIsPinned() {
        val selection = ModelSelectionStateHolder(initialPinnedIds = listOf("first", "second"))
        selection.enterSelection(model("first"))
        selection.toggleSelection(model("second"))
        val events = mutableListOf<String>()

        toggleSelectedPins(
            selection = selection,
            pin = { ids -> events += "pin:${ids.joinToString(",")}" },
            unpin = { ids -> events += "unpin:${ids.joinToString(",")}" },
            readPinned = {
                events += "read"
                emptyList()
            },
        )

        assertEquals(listOf("unpin:first,second", "read"), events)
        assertTrue(selection.pinnedIds.isEmpty())
        assertFalse(selection.isSelectionMode)
    }

    @Test
    fun toggleSelectedPinsTreatsPartiallyPinnedSelectionAsPinAll() {
        val selection = ModelSelectionStateHolder(initialPinnedIds = listOf("first"))
        selection.enterSelection(model("first"))
        selection.toggleSelection(model("second"))
        var pinned: List<String>? = null
        var unpinned: List<String>? = null

        toggleSelectedPins(
            selection = selection,
            pin = { pinned = it },
            unpin = { unpinned = it },
            readPinned = { listOf("second", "first") },
        )

        assertEquals(listOf("first", "second"), pinned)
        assertNull(unpinned)
        assertEquals(listOf("second", "first"), selection.pinnedIds)
        assertFalse(selection.isSelectionMode)
    }
}
