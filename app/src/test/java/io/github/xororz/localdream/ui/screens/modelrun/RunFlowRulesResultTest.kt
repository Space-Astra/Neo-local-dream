package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunFlowRulesResultTest {
    @Test
    fun shouldStitchResultOnSave_requiresEverySnapshotFlagAndHistoryMembership() {
        assertTrue(
            shouldStitchResultOnSave(
                isInpaintMode = true,
                hasCropRect = true,
                hasSelectedImageUri = true,
                hasOriginalImage = true,
                displayedHistoryId = 7L,
                stitchableHistoryIds = setOf(7L),
            ),
        )
        assertFalse(
            shouldStitchResultOnSave(
                isInpaintMode = false,
                hasCropRect = true,
                hasSelectedImageUri = true,
                hasOriginalImage = true,
                displayedHistoryId = 7L,
                stitchableHistoryIds = setOf(7L),
            ),
        )
        assertFalse(
            shouldStitchResultOnSave(
                isInpaintMode = true,
                hasCropRect = false,
                hasSelectedImageUri = true,
                hasOriginalImage = true,
                displayedHistoryId = 7L,
                stitchableHistoryIds = setOf(7L),
            ),
        )
        assertFalse(
            shouldStitchResultOnSave(
                isInpaintMode = true,
                hasCropRect = true,
                hasSelectedImageUri = false,
                hasOriginalImage = true,
                displayedHistoryId = 7L,
                stitchableHistoryIds = setOf(7L),
            ),
        )
        assertFalse(
            shouldStitchResultOnSave(
                isInpaintMode = true,
                hasCropRect = true,
                hasSelectedImageUri = true,
                hasOriginalImage = false,
                displayedHistoryId = 7L,
                stitchableHistoryIds = setOf(7L),
            ),
        )
        assertFalse(
            shouldStitchResultOnSave(
                isInpaintMode = true,
                hasCropRect = true,
                hasSelectedImageUri = true,
                hasOriginalImage = true,
                displayedHistoryId = null,
                stitchableHistoryIds = setOf(7L),
            ),
        )
        assertFalse(
            shouldStitchResultOnSave(
                isInpaintMode = true,
                hasCropRect = true,
                hasSelectedImageUri = true,
                hasOriginalImage = true,
                displayedHistoryId = 8L,
                stitchableHistoryIds = setOf(7L),
            ),
        )
        assertFalse(
            shouldStitchResultOnSave(
                isInpaintMode = true,
                hasCropRect = true,
                hasSelectedImageUri = true,
                hasOriginalImage = true,
                displayedHistoryId = 7L,
                stitchableHistoryIds = emptySet(),
            ),
        )
    }

    @Test
    fun isResultHistoryStitchable_requiresDisplayedIdInStitchableSet() {
        assertTrue(isResultHistoryStitchable(displayedHistoryId = 5L, stitchableHistoryIds = setOf(5L, 9L)))
        assertFalse(isResultHistoryStitchable(displayedHistoryId = 6L, stitchableHistoryIds = setOf(5L, 9L)))
        assertFalse(isResultHistoryStitchable(displayedHistoryId = null, stitchableHistoryIds = setOf(5L)))
        assertFalse(isResultHistoryStitchable(displayedHistoryId = 5L, stitchableHistoryIds = emptySet()))
    }

    @Test
    fun areResultActionsIdle_isFalseWhenEitherPreparationFlagIsSet() {
        assertTrue(areResultActionsIdle(isUpscaling = false, isUltrafixPreparing = false))
        assertFalse(areResultActionsIdle(isUpscaling = true, isUltrafixPreparing = false))
        assertFalse(areResultActionsIdle(isUpscaling = false, isUltrafixPreparing = true))
        assertFalse(areResultActionsIdle(isUpscaling = true, isUltrafixPreparing = true))
    }

    @Test
    fun stitchableIdsAfterPersist_replacesSetForNormalRunsAndKeepsItForUltrafix() {
        val existing = setOf(5L, 9L)
        assertEquals(existing, stitchableIdsAfterPersist(existing, savedId = 12L, wasUltrafix = true))
        assertEquals(setOf(12L), stitchableIdsAfterPersist(existing, savedId = 12L, wasUltrafix = false))
        assertEquals(emptySet<Long>(), stitchableIdsAfterPersist(emptySet(), savedId = 12L, wasUltrafix = true))
        assertEquals(setOf(12L), stitchableIdsAfterPersist(emptySet(), savedId = 12L, wasUltrafix = false))
    }

    @Test
    fun stitchableIdsAfterUpscaleSaved_addsSavedIdOnlyWhenSourceIsStitchable() {
        val existing = setOf(5L, 9L)
        assertEquals(
            setOf(5L, 9L, 10L),
            stitchableIdsAfterUpscaleSaved(existing, savedId = 10L, sourceIsStitchable = true),
        )
        assertEquals(existing, stitchableIdsAfterUpscaleSaved(existing, savedId = 10L, sourceIsStitchable = false))
        assertEquals(
            emptySet<Long>(),
            stitchableIdsAfterUpscaleSaved(emptySet(), savedId = 10L, sourceIsStitchable = false),
        )
    }

    @Test
    fun sourceSnapshotAfterGeneration_keepsPreviousOnlyForUltrafix() {
        val previous = ResultSourceSnapshot<String, String, String>(
            isInpaintMode = true,
            selectedImageUri = "uri-old",
            cropRect = "rect-old",
            hasOriginalImage = true,
        )
        val captured = ResultSourceSnapshot<String, String, String>()
        assertEquals(
            previous,
            sourceSnapshotAfterGeneration(previous = previous, captured = captured, wasUltrafix = true),
        )
        assertEquals(
            captured,
            sourceSnapshotAfterGeneration(previous = previous, captured = captured, wasUltrafix = false),
        )
    }

    @Test
    fun resultStateProperties_delegateToExtractedRules() {
        val fullSnapshot = ResultSourceSnapshot<String, String, String>(
            isInpaintMode = true,
            selectedImageUri = "uri",
            cropRect = "rect",
            hasOriginalImage = true,
        )
        val base = RunFlowResultState<String, String, String>(
            sourceSnapshot = fullSnapshot,
            currentDisplayedHistoryId = 7L,
            stitchableHistoryIds = setOf(7L),
        )
        assertTrue(base.shouldStitchOnSave)
        assertTrue(base.isDisplayedHistoryStitchable)
        assertTrue(base.resultActionsIdle)

        assertFalse(base.copy(sourceSnapshot = fullSnapshot.copy(isInpaintMode = false)).shouldStitchOnSave)
        assertFalse(base.copy(sourceSnapshot = fullSnapshot.copy(cropRect = null)).shouldStitchOnSave)
        assertFalse(base.copy(sourceSnapshot = fullSnapshot.copy(selectedImageUri = null)).shouldStitchOnSave)
        assertFalse(base.copy(sourceSnapshot = fullSnapshot.copy(hasOriginalImage = false)).shouldStitchOnSave)
        assertFalse(base.copy(currentDisplayedHistoryId = null).shouldStitchOnSave)
        assertFalse(base.copy(currentDisplayedHistoryId = null).isDisplayedHistoryStitchable)
        assertFalse(base.copy(currentDisplayedHistoryId = 8L).shouldStitchOnSave)
        assertFalse(base.copy(currentDisplayedHistoryId = 8L).isDisplayedHistoryStitchable)
        assertFalse(base.copy(isUpscaling = true).resultActionsIdle)
        assertFalse(base.copy(isUltrafixPreparing = true).resultActionsIdle)
    }
}
