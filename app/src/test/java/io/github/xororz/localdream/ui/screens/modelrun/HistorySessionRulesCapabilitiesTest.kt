package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistorySessionRulesCapabilitiesTest {
    private fun capabilities(
        bitmapReady: Boolean = true,
        detailIdle: Boolean = true,
        modelRunOnCpu: Boolean? = false,
        isRemote: Boolean = false,
        remoteHasUpscalers: Boolean = false,
        useImg2img: Boolean = true,
        modelIsSdxl: Boolean = true,
        cfg: Float = 1f,
        imageWidth: Int = 1024,
        imageHeight: Int = 1024,
        canvasWidth: Int = 1024,
        canvasHeight: Int = 1024,
    ): HistoryDetailCapabilities = historyDetailCapabilities(
        bitmapReady = bitmapReady,
        detailIdle = detailIdle,
        modelRunOnCpu = modelRunOnCpu,
        isRemote = isRemote,
        remoteHasUpscalers = remoteHasUpscalers,
        useImg2img = useImg2img,
        modelIsSdxl = modelIsSdxl,
        cfg = cfg,
        imageWidth = imageWidth,
        imageHeight = imageHeight,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
    )

    @Test
    fun bothActions_requireReadyBitmapAndIdleDetail() {
        val upscaleEligible = capabilities()
        assertTrue(upscaleEligible.canUpscale)
        assertFalse(upscaleEligible.canUltrafix)
        assertFalse(capabilities(bitmapReady = false).canUpscale)
        assertFalse(capabilities(detailIdle = false).canUpscale)

        val ultrafixEligible = capabilities(imageWidth = 2048, imageHeight = 2048)
        assertTrue(ultrafixEligible.canUltrafix)
        assertFalse(ultrafixEligible.canUpscale)
        assertFalse(capabilities(bitmapReady = false, imageWidth = 2048, imageHeight = 2048).canUltrafix)
        assertFalse(capabilities(detailIdle = false, imageWidth = 2048, imageHeight = 2048).canUltrafix)
    }

    @Test
    fun upscale_requiresNonCpuExecutionAndRemoteUpscalerSupport() {
        assertTrue(capabilities(modelRunOnCpu = false).canUpscale)
        assertFalse(capabilities(modelRunOnCpu = true).canUpscale)
        assertFalse(capabilities(modelRunOnCpu = null).canUpscale)
        assertFalse(capabilities(isRemote = true).canUpscale)
        assertTrue(capabilities(isRemote = true, remoteHasUpscalers = true).canUpscale)
        assertFalse(
            capabilities(
                modelRunOnCpu = true,
                isRemote = true,
                remoteHasUpscalers = true,
            ).canUpscale,
        )
        assertFalse(
            capabilities(
                modelRunOnCpu = null,
                isRemote = true,
                remoteHasUpscalers = false,
            ).canUpscale,
        )
    }

    @Test
    fun upscale_capsLongSideAt1024InEitherOrientation() {
        assertTrue(capabilities(imageWidth = 1, imageHeight = 1).canUpscale)
        assertTrue(capabilities(imageWidth = 1024, imageHeight = 768).canUpscale)
        assertTrue(capabilities(imageWidth = 768, imageHeight = 1024).canUpscale)
        assertTrue(capabilities(imageWidth = 1024, imageHeight = 1024).canUpscale)
        assertFalse(capabilities(imageWidth = 1025, imageHeight = 768).canUpscale)
        assertFalse(capabilities(imageWidth = 768, imageHeight = 1025).canUpscale)
        assertFalse(capabilities(imageWidth = 2048, imageHeight = 512).canUpscale)
    }

    @Test
    fun ultrafix_requiresImg2imgSdxlAndCfgExactlyOne() {
        val eligible = capabilities(imageWidth = 1536, imageHeight = 1024)
        assertTrue(eligible.canUltrafix)
        assertFalse(eligible.canUpscale)

        assertFalse(capabilities(imageWidth = 1536, imageHeight = 1024, useImg2img = false).canUltrafix)
        assertFalse(capabilities(imageWidth = 1536, imageHeight = 1024, modelIsSdxl = false).canUltrafix)
        assertFalse(capabilities(imageWidth = 1536, imageHeight = 1024, cfg = 0f).canUltrafix)
        assertFalse(capabilities(imageWidth = 1536, imageHeight = 1024, cfg = 0.99f).canUltrafix)
        assertFalse(capabilities(imageWidth = 1536, imageHeight = 1024, cfg = 1.01f).canUltrafix)
        assertFalse(capabilities(imageWidth = 1536, imageHeight = 1024, cfg = Float.NaN).canUltrafix)

        // UltraFix has its own backend gates; CPU/remote upscale limits do not affect it here.
        val onCpuRemoteWithoutUpscalers = capabilities(
            imageWidth = 1536,
            imageHeight = 1024,
            modelRunOnCpu = true,
            isRemote = true,
            remoteHasUpscalers = false,
        )
        assertFalse(onCpuRemoteWithoutUpscalers.canUpscale)
        assertTrue(onCpuRemoteWithoutUpscalers.canUltrafix)
    }

    @Test
    fun ultrafix_requiresLongSideAbove1024AndShortSideAtCanvasTile() {
        assertTrue(capabilities(imageWidth = 1536, imageHeight = 1024).canUltrafix)
        assertTrue(capabilities(imageWidth = 1024, imageHeight = 1536).canUltrafix)
        assertTrue(capabilities(imageWidth = 1025, imageHeight = 1024).canUltrafix)
        assertFalse(capabilities(imageWidth = 1024, imageHeight = 1024).canUltrafix)
        assertFalse(capabilities(imageWidth = 1536, imageHeight = 1023).canUltrafix)
        assertFalse(capabilities(imageWidth = 1023, imageHeight = 1536).canUltrafix)

        // A portrait canvas raises the tile to its taller side, while its width is irrelevant.
        assertTrue(
            capabilities(
                imageWidth = 2048,
                imageHeight = 2048,
                canvasWidth = 1024,
                canvasHeight = 2048,
            ).canUltrafix,
        )
        assertFalse(
            capabilities(
                imageWidth = 2048,
                imageHeight = 2047,
                canvasWidth = 1024,
                canvasHeight = 2048,
            ).canUltrafix,
        )
    }

    @Test
    fun ultrafix_canvasTileFloorsAt512AndGrowsWithLargerCanvas() {
        assertTrue(
            capabilities(
                imageWidth = 1536,
                imageHeight = 512,
                canvasWidth = 256,
                canvasHeight = 256,
            ).canUltrafix,
        )
        assertFalse(
            capabilities(
                imageWidth = 1536,
                imageHeight = 511,
                canvasWidth = 256,
                canvasHeight = 256,
            ).canUltrafix,
        )
        assertTrue(
            capabilities(
                imageWidth = 2048,
                imageHeight = 1024,
                canvasWidth = 512,
                canvasHeight = 512,
            ).canUltrafix,
        )
        assertTrue(
            capabilities(
                imageWidth = 2048,
                imageHeight = 2048,
                canvasWidth = 2048,
                canvasHeight = 1024,
            ).canUltrafix,
        )
        assertFalse(
            capabilities(
                imageWidth = 2048,
                imageHeight = 2047,
                canvasWidth = 2048,
                canvasHeight = 1024,
            ).canUltrafix,
        )
        assertFalse(
            capabilities(
                imageWidth = 2048,
                imageHeight = 1024,
                canvasWidth = 2048,
                canvasHeight = 1024,
            ).canUltrafix,
        )
        assertFalse(
            capabilities(
                imageWidth = 4096,
                imageHeight = 2047,
                canvasWidth = 2048,
                canvasHeight = 2048,
            ).canUltrafix,
        )
        assertTrue(
            capabilities(
                imageWidth = 4096,
                imageHeight = 2048,
                canvasWidth = 2048,
                canvasHeight = 2048,
            ).canUltrafix,
        )
    }
}
