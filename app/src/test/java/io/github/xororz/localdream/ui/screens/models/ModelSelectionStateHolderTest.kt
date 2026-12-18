package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSelectionStateHolderTest {
    private fun model(
        id: String,
        installed: Boolean = true,
        custom: Boolean = false,
    ) = Model(
        id = id,
        name = id,
        description = "",
        baseUrl = "",
        isDownloaded = installed,
        isCustom = custom,
    )

    @Test
    fun enterSelection_onlyAcceptsDownloadedModelAndIsIgnoredWhileActive() {
        val holder = ModelSelectionStateHolder()
        holder.enterSelection(model("downloadable", installed = false))
        assertFalse(holder.isSelectionMode)
        assertTrue(holder.selectedModels.isEmpty())

        val first = model("first")
        holder.enterSelection(first)
        assertTrue(holder.isSelectionMode)
        assertEquals(setOf(first), holder.selectedModels)

        val second = model("second")
        holder.enterSelection(second)
        assertEquals(setOf(first), holder.selectedModels)
    }

    @Test
    fun toggleSelection_addsAndRemovesDownloadedModelsAndExitsWhenEmpty() {
        val holder = ModelSelectionStateHolder()
        val first = model("first")
        val second = model("second")
        val unavailable = model("unavailable", installed = false)
        holder.enterSelection(first)

        holder.toggleSelection(second)
        assertEquals(setOf(first, second), holder.selectedModels)
        holder.toggleSelection(unavailable)
        assertEquals(setOf(first, second), holder.selectedModels)

        holder.toggleSelection(first)
        assertTrue(holder.isSelectionMode)
        holder.toggleSelection(second)
        assertFalse(holder.isSelectionMode)
        assertTrue(holder.selectedModels.isEmpty())
    }

    @Test
    fun renameCandidate_isOnlySingleSelectedCustomModel() {
        val holder = ModelSelectionStateHolder()
        val custom = model("custom", custom = true)
        val builtIn = model("built-in")
        val custom2 = model("custom2", custom = true)

        holder.enterSelection(custom)
        assertEquals(custom, holder.renameCandidate)

        holder.toggleSelection(custom2)
        assertNull(holder.renameCandidate)
        holder.toggleSelection(custom)
        // Only custom2 remains selected, so it becomes the rename candidate.
        assertEquals(custom2, holder.renameCandidate)

        holder.exitSelection()
        holder.enterSelection(builtIn)
        assertNull(holder.renameCandidate)
    }

    @Test
    fun consumeRename_closesDialogAndLeavesSelectionMode() {
        val holder = ModelSelectionStateHolder()
        val custom = model("custom", custom = true)
        holder.enterSelection(custom)
        holder.requestRename(custom)
        assertEquals(custom, holder.renameTarget)

        val consumed = holder.consumeRename()
        assertEquals(custom, consumed)
        assertNull(holder.renameTarget)
        assertFalse(holder.isSelectionMode)
        assertTrue(holder.selectedModels.isEmpty())
        assertNull(holder.consumeRename())
    }

    @Test
    fun deleteFlow_snapshotsSelectionAndKeepsHighlightUntilFinished() {
        val holder = ModelSelectionStateHolder()
        val first = model("first")
        val second = model("second")
        holder.enterSelection(first)
        holder.toggleSelection(second)

        holder.requestDelete()
        assertTrue(holder.showDeleteConfirm)
        val pending = holder.beginDelete()
        assertEquals(setOf(first, second), pending.toSet())
        assertFalse(holder.showDeleteConfirm)
        assertFalse(holder.isSelectionMode)
        assertEquals(2, holder.selectedCount)

        holder.finishDelete()
        assertTrue(holder.selectedModels.isEmpty())

        // Requesting delete with nothing selected does not open the dialog.
        holder.requestDelete()
        assertFalse(holder.showDeleteConfirm)
        assertTrue(holder.beginDelete().isEmpty())
    }

    @Test
    fun dismissActionsDoNotLeakState() {
        val holder = ModelSelectionStateHolder()
        val custom = model("custom", custom = true)
        holder.enterSelection(custom)
        holder.requestDelete()
        holder.dismissDelete()
        assertFalse(holder.showDeleteConfirm)
        assertTrue(holder.isSelectionMode)

        holder.requestRename(custom)
        holder.dismissRename()
        assertNull(holder.renameTarget)
    }

    @Test
    fun pinnedSelectionReportsAllPinnedAndFinishesPinToggle() {
        val holder = ModelSelectionStateHolder(initialPinnedIds = listOf("first"))
        val first = model("first")
        val second = model("second")
        holder.enterSelection(first)
        assertTrue(holder.allSelectedPinned)

        holder.toggleSelection(second)
        assertFalse(holder.allSelectedPinned)

        holder.finishPinToggle(listOf("second", "first"))
        assertEquals(listOf("second", "first"), holder.pinnedIds)
        assertFalse(holder.isSelectionMode)
        assertTrue(holder.selectedModels.isEmpty())

        holder.updatePinnedIds(listOf("second"))
        assertEquals(listOf("second"), holder.pinnedIds)
    }
}
