package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunPageResultLogicTest {
    @Test
    fun deriveResultQuickActionsState_returnsNullWithoutBitmap() {
        assertNull(
            deriveResultQuickActionsState(
                hasBitmap = false,
                isFavorite = true,
                showReportButton = true,
                showUpscaleButton = true,
                upscaleEnabled = true,
                showUltrafixButton = true,
                ultrafixEnabled = true,
            ),
        )
    }

    @Test
    fun deriveResultQuickActionsState_showsAllActionsWhenGatesAreOpen() {
        val state = deriveResultQuickActionsState(
            hasBitmap = true,
            isFavorite = false,
            showReportButton = true,
            showUpscaleButton = true,
            upscaleEnabled = true,
            showUltrafixButton = true,
            ultrafixEnabled = true,
        )
        assertEquals(
            ResultQuickActionsState(
                showFavorite = true,
                showReport = true,
                showUpscale = true,
                upscaleEnabled = true,
                showUltrafix = true,
                ultrafixEnabled = true,
            ),
            state,
        )
    }

    @Test
    fun deriveResultQuickActionsState_hidesFavoriteWithoutHistoryRow() {
        val state = deriveResultQuickActionsState(
            hasBitmap = true,
            isFavorite = null,
            showReportButton = false,
            showUpscaleButton = true,
            upscaleEnabled = true,
            showUltrafixButton = true,
            ultrafixEnabled = false,
        )
        assertEquals(
            ResultQuickActionsState(
                showFavorite = false,
                showReport = false,
                showUpscale = true,
                upscaleEnabled = true,
                showUltrafix = true,
                ultrafixEnabled = false,
            ),
            state,
        )
    }

    @Test
    fun deriveResultQuickActionsState_keepsGatedButtonsVisibleButDisabled() {
        val state = deriveResultQuickActionsState(
            hasBitmap = true,
            isFavorite = true,
            showReportButton = false,
            showUpscaleButton = true,
            upscaleEnabled = false,
            showUltrafixButton = true,
            ultrafixEnabled = false,
        )
        assertEquals(
            ResultQuickActionsState(
                showFavorite = true,
                showReport = false,
                showUpscale = true,
                upscaleEnabled = false,
                showUltrafix = true,
                ultrafixEnabled = false,
            ),
            state,
        )
    }

    @Test
    fun deriveResultQuickActionsState_hiddenButtonsNeverReportEnabled() {
        val state = deriveResultQuickActionsState(
            hasBitmap = true,
            isFavorite = null,
            showReportButton = true,
            showUpscaleButton = false,
            upscaleEnabled = true,
            showUltrafixButton = false,
            ultrafixEnabled = true,
        )
        assertEquals(
            ResultQuickActionsState(
                showFavorite = false,
                showReport = true,
                showUpscale = false,
                upscaleEnabled = false,
                showUltrafix = false,
                ultrafixEnabled = false,
            ),
            state,
        )
    }

    @Test
    fun shouldShowResultThumbnailStrip_requiresMoreThanOneRecentItem() {
        assertFalse(shouldShowResultThumbnailStrip(0))
        assertFalse(shouldShowResultThumbnailStrip(1))
        assertTrue(shouldShowResultThumbnailStrip(2))
        assertTrue(shouldShowResultThumbnailStrip(RESULT_THUMBNAIL_LIMIT + 5))
    }

    @Test
    fun resultGenerationTimeLabel_fallsBackToUnknownOnlyForMissingValue() {
        assertEquals("unknown", resultGenerationTimeLabel(null))
        assertEquals("1.8s", resultGenerationTimeLabel("1.8s"))
        assertEquals("", resultGenerationTimeLabel(""))
    }
}
