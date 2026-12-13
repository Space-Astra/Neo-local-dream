package io.github.xororz.localdream.ui.screens

import io.github.xororz.localdream.data.DitEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomDitAssemblyHelperTest {
    @Test
    fun resolvesExpectedWeightFileNamesForNativePipeline() {
        assertEquals(
            "dit.gguf",
            CustomDitAssemblyHelper.resolveDitWeightFileName("flux-2-klein-9b-Q4_0.gguf"),
        )
        assertEquals(
            DitEngine.CONVROT_DIT,
            CustomDitAssemblyHelper.resolveDitWeightFileName("zimage_turbo_w4a4.safetensors"),
        )
        assertEquals(
            DitEngine.CONVROT_DIT,
            CustomDitAssemblyHelper.resolveDitWeightFileName("qwen_image_2.1-int4_convrot.safetensors"),
        )
        assertEquals(
            "dit.safetensors",
            CustomDitAssemblyHelper.resolveDitWeightFileName("z-image-turbo_fp8_scaled_e4m3fn_KJ.safetensors"),
        )
    }

    @Test
    fun requiresVisionProjectorMatchesNativePipelineLayout() {
        assertFalse(CustomDitAssemblyHelper.requiresVisionProjector("zimage"))
        assertFalse(CustomDitAssemblyHelper.requiresVisionProjector("klein"))
        assertTrue(CustomDitAssemblyHelper.requiresVisionProjector("qwen21"))
        assertTrue(CustomDitAssemblyHelper.requiresVisionProjector("krea2turbo"))
    }
}
