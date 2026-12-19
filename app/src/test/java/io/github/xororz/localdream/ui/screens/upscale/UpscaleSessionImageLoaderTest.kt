package io.github.xororz.localdream.ui.screens.upscale

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpscaleSessionImageLoaderTest {
    @Test
    fun upscaleImageRejection_missingDimensionsAreUnreadable() {
        assertEquals(
            UpscaleImageRejection.UNREADABLE,
            upscaleImageRejection(width = null, height = null, enforceMaxPixels = false),
        )
        assertEquals(
            UpscaleImageRejection.UNREADABLE,
            upscaleImageRejection(width = null, height = 1024, enforceMaxPixels = true),
        )
        assertEquals(
            UpscaleImageRejection.UNREADABLE,
            upscaleImageRejection(width = 1024, height = null, enforceMaxPixels = true),
        )
    }

    @Test
    fun upscaleImageRejection_overBudgetIsTooLargeOnlyWhenEnforced() {
        assertEquals(
            UpscaleImageRejection.TOO_LARGE,
            upscaleImageRejection(width = 3000, height = 3000, enforceMaxPixels = true),
        )
        assertNull(upscaleImageRejection(width = 3000, height = 3000, enforceMaxPixels = false))
    }

    @Test
    fun upscaleImageRejection_acceptsExactBudgetAndRejectsOnePixelMore() {
        assertNull(upscaleImageRejection(width = 2048, height = 2048, enforceMaxPixels = true))
        assertEquals(
            UpscaleImageRejection.TOO_LARGE,
            upscaleImageRejection(width = 2048, height = 2049, enforceMaxPixels = true),
        )
    }

    @Test
    fun upscaleImageRejection_handlesDegenerateAndLargeDimensions() {
        assertNull(upscaleImageRejection(width = 0, height = 4096, enforceMaxPixels = true))
        assertEquals(
            UpscaleImageRejection.TOO_LARGE,
            upscaleImageRejection(width = 100_000, height = 100_000, enforceMaxPixels = true),
        )
    }

    @Test
    fun applyInitialUpscaleImage_missingFileReportsUnreadableMessage() = runBlocking {
        val holder = UpscaleSessionStateHolder()
        val missingPath = File(
            System.getProperty("java.io.tmpdir") ?: ".",
            "upscale-session-missing-${System.nanoTime()}.png",
        ).absolutePath

        applyInitialUpscaleImage(
            holder = holder,
            initialImagePath = missingPath,
            enforceMaxPixels = true,
            tooLargeMessage = { width, height -> "too large ${width}x$height" },
            unreadableMessage = "failed to load",
        )

        assertEquals("failed to load", holder.errorMessage)
        assertNull(holder.selectedImageUri)
        assertNull(holder.selectedBitmap)
    }
}
