package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Top-level pages hosted by the run screen pager, in top-bar tab order. */
internal enum class RunTailPage(val index: Int) {
    PROMPT(0),
    RESULT(1),
    HISTORY(2),
}

internal fun runTailPageAt(index: Int): RunTailPage? = RunTailPage.entries.firstOrNull { it.index == index }

/** Only the result and history pages need the prompt-field focus/suggestions dropped. */
internal fun shouldClearPromptFocusOnPageChange(page: Int): Boolean = page != RunTailPage.PROMPT.index

/** The large top bar hides its title once collapsed past halfway. */
internal fun shouldShowRunTailTitle(collapsedFraction: Float): Boolean = collapsedFraction < 0.5f

/** Remote mode with an unreachable host and no catalog entry shows the offline state. */
internal fun shouldShowRunTailOfflineState(
    hasModel: Boolean,
    isRemote: Boolean,
    isCheckingBackend: Boolean,
): Boolean = !hasModel && isRemote && !isCheckingBackend

@Immutable
internal data class RunTailShellState(
    val selectedPage: Int = RunTailPage.PROMPT.index,
) {
    val selectedTab: RunTailPage
        get() = runTailPageAt(selectedPage) ?: RunTailPage.PROMPT
}

/**
 * Owns the run screen shell's selected tab. The pager remains the source of
 * truth for scrolling (generation and handoff flows also animate it); this
 * holder mirrors its visible page and resolves top-bar tab clicks so the tab
 * highlight, focus-clear policy and offline-state rules stay JVM-testable.
 */
@Stable
internal class RunTailShellStateHolder(
    initialPage: Int = RunTailPage.PROMPT.index,
) {
    var state by mutableStateOf(
        RunTailShellState(
            selectedPage = runTailPageAt(initialPage)?.index ?: RunTailPage.PROMPT.index,
        ),
    )
        private set

    fun isTabSelected(index: Int): Boolean = state.selectedPage == index && runTailPageAt(index) != null

    /** Resolves a tab click to its pager target; out-of-range indices are ignored. */
    fun requestTabSelection(index: Int): Int? = runTailPageAt(index)?.index

    /**
     * Mirrors the pager's visible page into the selected tab. Unknown pages are
     * ignored so a transient pager position cannot corrupt the highlight.
     */
    fun onVisiblePageChanged(page: Int) {
        val resolved = runTailPageAt(page)?.index ?: return
        if (state.selectedPage != resolved) {
            state = state.copy(selectedPage = resolved)
        }
    }
}
