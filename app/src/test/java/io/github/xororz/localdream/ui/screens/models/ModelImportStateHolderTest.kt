package io.github.xororz.localdream.ui.screens.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelImportStateHolderTest {
    @Test
    fun dialogsOpenAndDismissIndependently() {
        val holder = ModelImportStateHolder()
        assertFalse(holder.state.showCustomModelDialog)

        holder.openCustomModelDialog()
        holder.openCustomNpuModelDialog()
        holder.openCustomDitModelDialog()
        assertTrue(holder.state.showCustomModelDialog)
        assertTrue(holder.state.showCustomNpuModelDialog)
        assertTrue(holder.state.showCustomDitModelDialog)

        holder.dismissCustomModelDialog()
        assertFalse(holder.state.showCustomModelDialog)
        assertTrue(holder.state.showCustomNpuModelDialog)
        holder.dismissCustomNpuModelDialog()
        holder.dismissCustomDitModelDialog()
        assertFalse(holder.state.showCustomNpuModelDialog)
        assertFalse(holder.state.showCustomDitModelDialog)
    }

    @Test
    fun customConversionTracksProgressAndStopsOnFinish() {
        val holder = ModelImportStateHolder()
        holder.startConversion()
        assertTrue(holder.state.isConverting)
        assertNull(holder.state.extractByteProgress)

        holder.setConversionProgress("Converting 3/10")
        assertEquals("Converting 3/10", holder.state.conversionProgress)

        holder.finishConversion()
        assertFalse(holder.state.isConverting)
        assertEquals("Converting 3/10", holder.state.conversionProgress)
    }

    @Test
    fun npuExtractionStartsWithCleanByteProgressAndClearsItOnFinish() {
        val holder = ModelImportStateHolder()
        holder.startNpuExtraction()
        holder.setExtractByteProgress(64L, 256L, 0.25f)
        assertTrue(holder.state.isConverting)
        assertEquals(ExtractByteProgress(64L, 256L, 0.25f), holder.state.extractByteProgress)

        holder.finishNpuExtraction()
        assertFalse(holder.state.isConverting)
        assertNull(holder.state.extractByteProgress)

        // A second run starts clean even if progress was reported without finish.
        holder.startNpuExtraction()
        holder.setExtractByteProgress(1L, 2L, 0.5f)
        holder.startNpuExtraction()
        assertNull(holder.state.extractByteProgress)
    }

    @Test
    fun ditAssemblySeedsModelNameAndReportsEachFile() {
        val holder = ModelImportStateHolder()
        holder.startDitAssembly("my_dit")
        assertTrue(holder.state.isConverting)
        assertEquals("my_dit", holder.state.conversionProgress)

        holder.setConversionProgress("dit.safetensors")
        assertEquals("dit.safetensors", holder.state.conversionProgress)

        holder.finishDitAssembly()
        assertFalse(holder.state.isConverting)
    }
}
