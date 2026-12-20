package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.flow.flowOf

/**
 * Root remember factory for the run screen. Builds the environment and domain
 * holders, then collects the history feeds and live parameter/generation
 * snapshots into one [RunRootState] container. It is called directly from the
 * screen entry so every observed state read stays in the screen's composition
 * scope and recomposes the shell exactly like the previous inline wiring.
 */
@Composable
internal fun rememberRunRootState(
    modelId: String,
    isRemote: Boolean,
): RunRootState {
    val env = rememberRunRootEnvironment(modelId = modelId, isRemote = isRemote)
    val holders = rememberRunRootHolders(env)
    val historyManager = env.historyManager
    val historyFilter = holders.dialogsState.historyFilter

    // History state
    val pagedHistory = remember(historyFilter) { historyManager.pager(historyFilter) }
        .collectAsLazyPagingItems()
    val historyTotalCount by remember(historyFilter) { historyManager.observeCount(historyFilter) }
        .collectAsState(initial = 0)
    // Bounded newest-first feed for the result-page thumbnail strip and the
    // seed-on-open effect; avoids materializing the full history.
    val recentHistory by remember(historyFilter) { historyManager.observeRecent(historyFilter, 20) }
        .collectAsState(initial = emptyList())

    // Favorite flag of the image currently on the result page, looked up by id
    // so it stays correct even when the row isn't in a loaded history page.
    val displayedFavorite by remember(holders.resultState.currentDisplayedHistoryId) {
        holders.resultState.currentDisplayedHistoryId
            ?.let { historyManager.observeFavorite(it) }
            ?: flowOf(null)
    }.collectAsState(initial = null)

    val parameterState = holders.parameterState
    val cfg by parameterState.cfgState
    val aspectRatio by parameterState.aspectRatioState
    val currentWidth by parameterState.widthState
    val currentHeight by parameterState.heightState
    val ultrafixSteps by parameterState.ultrafixStepsState
    val ultrafixDenoiseSteps by parameterState.ultrafixDenoiseStepsState
    val ultrafixQualityDenoise by parameterState.ultrafixQualityDenoiseState

    val generationState = holders.generationState
    val snapshots = RunRootSnapshots(
        cfg = cfg,
        aspectRatio = aspectRatio,
        currentWidth = currentWidth,
        currentHeight = currentHeight,
        ultrafixSteps = ultrafixSteps,
        ultrafixDenoiseSteps = ultrafixDenoiseSteps,
        ultrafixQualityDenoise = ultrafixQualityDenoise,
        isRunning = generationState.isRunning,
        errorMessage = generationState.errorMessage,
        isCheckingBackend = generationState.isCheckingBackend,
        backendReady = generationState.backendReady,
        returnedSeed = generationState.returnedSeed,
        backendRestartTrigger = generationState.backendRestartTrigger,
        hasInitialized = generationState.hasInitialized,
        historyFilter = historyFilter,
        pagedHistory = pagedHistory,
        historyTotalCount = historyTotalCount,
        recentHistory = recentHistory,
        displayedFavorite = displayedFavorite,
    )
    return RunRootState(
        env = env,
        holders = holders,
        snapshots = snapshots,
    )
}
