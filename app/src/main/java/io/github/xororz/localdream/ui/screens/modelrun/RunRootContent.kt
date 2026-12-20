package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Explicit-parameter content assembly for the run screen. Receives the single
 * [RunRootState] container built by [rememberRunRootState] plus the navigation
 * exit callback, creates the screen-level [RunRootActions], and calls the
 * effect, surface, overlay and dialog hosts in their original order. Every
 * host keeps its previous explicit parameters; only the wiring is centralized
 * here so [io.github.xororz.localdream.ui.screens.ModelRunScreen] stays a thin
 * public entry point.
 */
@Composable
internal fun RunRootContent(
    state: RunRootState,
    initialAction: String,
    initialHistoryId: Long,
    onExit: () -> Unit,
) {
    val actions = remember(state, onExit) {
        RunRootActions(root = state, onExit = onExit)
    }

    RunRootCoreEffectsHost(
        state = state,
        actions = actions,
        initialAction = initialAction,
        initialHistoryId = initialHistoryId,
    )
    RunRootGenerationEffectsHost(state = state)
    RunRootTailHost(state = state, actions = actions)
    RunRootResultOverlaysHost(state = state, actions = actions)
    RunRootFlowUltrafixDialogsHost(state = state, actions = actions)
    RunRootParameterDialogsHost(state = state, actions = actions)
    RunRootUpscalerDialogHost(state = state, actions = actions)
    RunRootBlockingOverlaysHost(state = state)
    RunRootHistoryDialogsHost(state = state, actions = actions)
}
