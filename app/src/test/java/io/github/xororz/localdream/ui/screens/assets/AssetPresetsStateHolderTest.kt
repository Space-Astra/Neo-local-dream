package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.db.GenerationPresetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetPresetsStateHolderTest {
    private fun preset(id: Long, name: String) = GenerationPresetEntity(
        id = id,
        name = name,
        updatedAt = 1234L,
    )

    @Test
    fun tagImportBusy_setsAndClearsFlag() {
        val holder = AssetPresetsStateHolder()
        assertFalse(holder.state.tagImportBusy)

        holder.setTagImportBusy(true)
        assertTrue(holder.state.tagImportBusy)

        holder.setTagImportBusy(false)
        assertFalse(holder.state.tagImportBusy)
    }

    @Test
    fun createPreset_opensBlankEditorAndDismissClearsIt() {
        val holder = AssetPresetsStateHolder()
        assertFalse(holder.state.isEditorVisible)
        assertNull(holder.state.editorInitial)

        holder.requestCreatePreset()
        assertTrue(holder.state.showCreatePresetDialog)
        assertNull(holder.state.editingPreset)
        assertTrue(holder.state.isEditorVisible)
        assertNull(holder.state.editorInitial)

        holder.dismissPresetEditor()
        assertFalse(holder.state.showCreatePresetDialog)
        assertNull(holder.state.editingPreset)
        assertFalse(holder.state.isEditorVisible)
        assertNull(holder.state.editorInitial)
    }

    @Test
    fun editPreset_switchesToExistingTargetAndCreateSwitchesBack() {
        val holder = AssetPresetsStateHolder()
        val existing = preset(8L, "Portrait")

        holder.requestCreatePreset()
        holder.requestEditPreset(existing)
        assertFalse(holder.state.showCreatePresetDialog)
        assertEquals(existing, holder.state.editingPreset)
        assertTrue(holder.state.isEditorVisible)
        assertEquals(existing, holder.state.editorInitial)

        holder.requestCreatePreset()
        assertTrue(holder.state.showCreatePresetDialog)
        assertNull(holder.state.editingPreset)
        assertTrue(holder.state.isEditorVisible)
        assertNull(holder.state.editorInitial)
    }

    @Test
    fun deletePreset_targetAndDismissLeaveUnrelatedStateAlone() {
        val holder = AssetPresetsStateHolder()
        val existing = preset(11L, "Painting")
        val another = preset(12L, "Ink")

        holder.setTagImportBusy(true)
        holder.requestEditPreset(existing)
        holder.requestDeletePreset(existing)
        assertEquals(existing, holder.state.presetToDelete)
        assertTrue(holder.state.tagImportBusy)
        assertEquals(existing, holder.state.editingPreset)

        holder.requestDeletePreset(another)
        assertEquals(another, holder.state.presetToDelete)

        holder.dismissDeletePreset()
        assertNull(holder.state.presetToDelete)
        assertTrue(holder.state.tagImportBusy)
        assertEquals(existing, holder.state.editingPreset)
        assertTrue(holder.state.isEditorVisible)
    }
}
