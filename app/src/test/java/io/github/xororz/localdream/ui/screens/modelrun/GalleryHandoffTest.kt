package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryHandoffTest {
    @Test
    fun fromWire_parsesKnownActionsAndFallsBackToNone() {
        assertEquals(GalleryRunAction.NONE, GalleryRunAction.fromWire(null))
        assertEquals(GalleryRunAction.NONE, GalleryRunAction.fromWire(""))
        assertEquals(GalleryRunAction.NONE, GalleryRunAction.fromWire("delete"))
        assertEquals(GalleryRunAction.NONE, GalleryRunAction.fromWire("none"))
        assertEquals(GalleryRunAction.REPRODUCE, GalleryRunAction.fromWire("reproduce"))
        assertEquals(GalleryRunAction.EDIT, GalleryRunAction.fromWire("edit"))
        assertEquals(GalleryRunAction.ULTRAFIX, GalleryRunAction.fromWire("ultrafix"))
    }

    @Test
    fun shouldApply_onlyAfterInitForSupportedActionsWithValidId() {
        assertTrue(
            shouldApplyGalleryHandoff(
                GalleryRunAction.REPRODUCE,
                historyId = 42L,
                initialized = true,
                alreadyApplied = false,
            ),
        )
        assertTrue(
            shouldApplyGalleryHandoff(
                GalleryRunAction.EDIT,
                historyId = 0L,
                initialized = true,
                alreadyApplied = false,
            ),
        )
        assertFalse(
            shouldApplyGalleryHandoff(
                GalleryRunAction.REPRODUCE,
                historyId = 42L,
                initialized = false,
                alreadyApplied = false,
            ),
        )
        assertFalse(
            shouldApplyGalleryHandoff(
                GalleryRunAction.REPRODUCE,
                historyId = 42L,
                initialized = true,
                alreadyApplied = true,
            ),
        )
        assertFalse(
            shouldApplyGalleryHandoff(
                GalleryRunAction.NONE,
                historyId = 42L,
                initialized = true,
                alreadyApplied = false,
            ),
        )
        assertFalse(
            shouldApplyGalleryHandoff(
                GalleryRunAction.EDIT,
                historyId = -1L,
                initialized = true,
                alreadyApplied = false,
            ),
        )
    }

    @Test
    fun shouldApply_ultrafixUsesStagedFileInsteadOfHistoryId() {
        assertTrue(
            shouldApplyGalleryHandoff(
                GalleryRunAction.ULTRAFIX,
                historyId = -1L,
                initialized = true,
                alreadyApplied = false,
            ),
        )
        assertFalse(
            shouldApplyGalleryHandoff(
                GalleryRunAction.ULTRAFIX,
                historyId = -1L,
                initialized = false,
                alreadyApplied = false,
            ),
        )
        assertFalse(
            shouldApplyGalleryHandoff(
                GalleryRunAction.ULTRAFIX,
                historyId = -1L,
                initialized = true,
                alreadyApplied = true,
            ),
        )
    }
}
