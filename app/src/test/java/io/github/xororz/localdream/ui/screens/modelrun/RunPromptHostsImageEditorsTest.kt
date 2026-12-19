package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Test

class RunPromptHostsImageEditorsTest {
    @Test
    fun resolveCropSize_fixedCanvasWideRatio_usesCenteredAspectTarget() {
        assertEquals(
            Pair(1024, 576),
            resolveRunPromptHostCropSize(
                usesFixedCanvas = true,
                aspectRatio = "16:9",
                currentWidth = 1024,
                currentHeight = 1024,
            ),
        )
        assertEquals(
            Pair(1024, 768),
            resolveRunPromptHostCropSize(
                usesFixedCanvas = true,
                aspectRatio = "4:3",
                currentWidth = 1024,
                currentHeight = 1024,
            ),
        )
    }

    @Test
    fun resolveCropSize_fixedCanvasTallRatio_usesCenteredAspectTarget() {
        assertEquals(
            Pair(576, 1024),
            resolveRunPromptHostCropSize(
                usesFixedCanvas = true,
                aspectRatio = "9:16",
                currentWidth = 1024,
                currentHeight = 1024,
            ),
        )
    }

    @Test
    fun resolveCropSize_nonFixedCanvas_usesConfiguredCanvas() {
        assertEquals(
            Pair(640, 480),
            resolveRunPromptHostCropSize(
                usesFixedCanvas = false,
                aspectRatio = "16:9",
                currentWidth = 640,
                currentHeight = 480,
            ),
        )
    }

    @Test
    fun resolveCropSize_squareOrMalformedFixedCanvasRatio_fallsBackToCanvas() {
        listOf("1:1", "", "wide", "0:1", "16:9:4", "16:0").forEach { ratio ->
            assertEquals(
                ratio,
                Pair(768, 512),
                resolveRunPromptHostCropSize(
                    usesFixedCanvas = true,
                    aspectRatio = ratio,
                    currentWidth = 768,
                    currentHeight = 512,
                ),
            )
        }
    }
}
