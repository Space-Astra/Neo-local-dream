package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RunTailShellStateHolderTest {
    @Test
    fun pageMapping_coversPromptResultHistoryAndRejectsUnknownIndices() {
        assertEquals(RunTailPage.PROMPT, runTailPageAt(0))
        assertEquals(RunTailPage.RESULT, runTailPageAt(1))
        assertEquals(RunTailPage.HISTORY, runTailPageAt(2))
        assertNull(runTailPageAt(-1))
        assertNull(runTailPageAt(3))
        assertEquals(listOf(0, 1, 2), RunTailPage.entries.map { it.index })
    }

    @Test
    fun initialState_selectsPromptTab() {
        val holder = RunTailShellStateHolder()

        assertEquals(RunTailPage.PROMPT.index, holder.state.selectedPage)
        assertEquals(RunTailPage.PROMPT, holder.state.selectedTab)
        assertTrue(holder.isTabSelected(0))
        assertFalse(holder.isTabSelected(1))
        assertFalse(holder.isTabSelected(2))
        assertFalse(holder.isTabSelected(-1))
        assertFalse(holder.isTabSelected(3))
    }

    @Test
    fun invalidInitialPage_fallsBackToPrompt() {
        assertEquals(RunTailPage.PROMPT.index, RunTailShellStateHolder(-1).state.selectedPage)
        assertEquals(RunTailPage.PROMPT.index, RunTailShellStateHolder(3).state.selectedPage)
        assertEquals(RunTailPage.RESULT.index, RunTailShellStateHolder(1).state.selectedPage)
    }

    @Test
    fun requestTabSelection_resolvesOnlyValidTargetsWithoutChangingVisiblePage() {
        val holder = RunTailShellStateHolder()

        assertEquals(0, holder.requestTabSelection(0))
        assertEquals(1, holder.requestTabSelection(1))
        assertEquals(2, holder.requestTabSelection(2))
        assertNull(holder.requestTabSelection(-1))
        assertNull(holder.requestTabSelection(3))
        assertEquals(RunTailPage.PROMPT.index, holder.state.selectedPage)
    }

    @Test
    fun onVisiblePageChanged_tracksPagerAcrossAllPages() {
        val holder = RunTailShellStateHolder()

        holder.onVisiblePageChanged(1)
        assertEquals(RunTailPage.RESULT.index, holder.state.selectedPage)
        assertEquals(RunTailPage.RESULT, holder.state.selectedTab)
        assertFalse(holder.isTabSelected(0))
        assertTrue(holder.isTabSelected(1))

        holder.onVisiblePageChanged(2)
        assertEquals(RunTailPage.HISTORY.index, holder.state.selectedPage)
        assertTrue(holder.isTabSelected(2))

        holder.onVisiblePageChanged(0)
        assertEquals(RunTailPage.PROMPT.index, holder.state.selectedPage)
        assertTrue(holder.isTabSelected(0))
    }

    @Test
    fun onVisiblePageChanged_isIdempotentAndIgnoresUnknownPages() {
        val holder = RunTailShellStateHolder()
        val initial = holder.state

        holder.onVisiblePageChanged(0)
        assertSame(initial, holder.state)

        holder.onVisiblePageChanged(2)
        val history = holder.state
        holder.onVisiblePageChanged(2)
        assertSame(history, holder.state)

        holder.onVisiblePageChanged(-1)
        holder.onVisiblePageChanged(3)
        assertEquals(RunTailPage.HISTORY.index, holder.state.selectedPage)
        assertSame(history, holder.state)
    }

    @Test
    fun promptFocusIsClearedOnlyWhenLeavingPromptPage() {
        assertFalse(shouldClearPromptFocusOnPageChange(RunTailPage.PROMPT.index))
        assertTrue(shouldClearPromptFocusOnPageChange(RunTailPage.RESULT.index))
        assertTrue(shouldClearPromptFocusOnPageChange(RunTailPage.HISTORY.index))
        assertTrue(shouldClearPromptFocusOnPageChange(3))
    }

    @Test
    fun topBarTitle_usesStrictHalfCollapseThreshold() {
        assertTrue(shouldShowRunTailTitle(0f))
        assertTrue(shouldShowRunTailTitle(0.49f))
        assertFalse(shouldShowRunTailTitle(0.5f))
        assertFalse(shouldShowRunTailTitle(0.75f))
        assertFalse(shouldShowRunTailTitle(1f))
    }

    @Test
    fun offlineState_requiresRemoteMissingModelAndFinishedHealthCheck() {
        val expectedTrue = Triple(false, true, false)
        for (hasModel in listOf(false, true)) {
            for (isRemote in listOf(false, true)) {
                for (isCheckingBackend in listOf(false, true)) {
                    val actual = shouldShowRunTailOfflineState(
                        hasModel = hasModel,
                        isRemote = isRemote,
                        isCheckingBackend = isCheckingBackend,
                    )
                    val expected = Triple(hasModel, isRemote, isCheckingBackend) == expectedTrue
                    assertEquals(
                        "hasModel=$hasModel isRemote=$isRemote checking=$isCheckingBackend",
                        expected,
                        actual,
                    )
                }
            }
        }
    }
}
