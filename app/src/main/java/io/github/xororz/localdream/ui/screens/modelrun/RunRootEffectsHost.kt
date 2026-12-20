package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState

/**
 * Explicit-parameter wiring for the core session effects. The host receives
 * the existing holders through [RunRootState] and the screen-level callbacks
 * through [RunRootActions]; startup, handoff and lifecycle behaviour stay in
 * [RunCoreEffectsHost].
 */
@Composable
internal fun RunRootCoreEffectsHost(
    state: RunRootState,
    actions: RunRootActions,
    initialAction: String,
    initialHistoryId: Long,
) {
    val env = state.env
    val holders = state.holders
    RunCoreEffectsHost(
        inputs = holders.core,
        modelId = env.modelId,
        model = env.model,
        isRemote = env.isRemote,
        initialAction = initialAction,
        initialHistoryId = initialHistoryId,
        hasInitialized = holders.generationState.hasInitialized,
        backendHost = env.backendHost,
        backendReady = holders.generationState.backendReady,
        backendState = env.backendState,
        isCheckingBackend = holders.generationState.isCheckingBackend,
        errorMessage = holders.generationState.errorMessage,
        generationPreferences = env.generationPreferences,
        modelRepository = env.modelRepository,
        remoteRepository = env.remoteRepository,
        historyManager = env.historyManager,
        screenDialogs = holders.screenDialogs,
        generationFlow = holders.generationFlow,
        resultFlow = holders.resultFlow,
        recentHistory = state.snapshots.recentHistory,
        pagerState = env.pagerState,
        ultrafixReadiness = holders.ultrafixReadiness,
        onApplyReproducedParams = actions::applyReproducedParams,
        onSendBitmapToImg2img = actions::sendBitmapToImg2img,
    )
}

/** Explicit-parameter wiring for the generation-lifecycle effects host. */
@Composable
internal fun RunRootGenerationEffectsHost(state: RunRootState) {
    val env = state.env
    val holders = state.holders
    val generationState = holders.generationState
    RunGenerationEffectsHost(
        generationFlow = holders.generationFlow,
        generationState = generationState,
        coordinator = holders.generationCoordinator,
        serviceState = env.serviceState,
        backendRestartTrigger = generationState.backendRestartTrigger,
        hasInitialized = generationState.hasInitialized,
        supportsReferenceEditing = env.traits.supportsReferenceEditing,
        runOnCpu = env.traits.runOnCpu,
        showAdvancedSettings = holders.dialogsState.showAdvancedSettings,
        remoteClient = env.remoteClient,
        model = env.model,
        backendFailedMessage = env.messages.backendFailed,
        remoteSelectFailedMessage = env.messages.remoteSelectFailed,
    )
}

/**
 * Explicit-parameter wiring for the main run surface (top bar, prompt/result/
 * history pager and editors). The exit callback tears down through
 * [RunRootActions.exit] before popping the back stack.
 */
@Composable
internal fun RunRootTailHost(state: RunRootState, actions: RunRootActions) {
    val env = state.env
    val holders = state.holders
    val snapshots = state.snapshots
    RunTailScreenHost(
        shell = env.shellState,
        pagerState = env.pagerState,
        modelId = env.modelId,
        model = env.model,
        backendHost = env.backendHost,
        isRemote = env.isRemote,
        isCheckingBackend = snapshots.isCheckingBackend,
        isRunning = snapshots.isRunning,
        serviceInProgress = env.serviceState is GenerationState.Progress,
        backendReady = snapshots.backendReady,
        errorMessage = snapshots.errorMessage,
        useImg2img = holders.core.useImg2img,
        supportsReferenceEditing = env.traits.supportsReferenceEditing,
        remoteHasUpscalers = env.remoteHasUpscalers,
        ultrafixReadiness = holders.ultrafixReadiness,
        presets = env.presets,
        promptField = holders.promptField,
        negativePromptField = holders.negativePromptField,
        tagAutocompleteAvailable = holders.core.tagAutocompleteAvailable,
        mediaPickers = holders.mediaPickers,
        generationFlow = holders.generationFlow,
        generationCoordinator = holders.generationCoordinator,
        resultFlow = holders.resultFlow,
        resultSave = holders.resultSave,
        editFlow = holders.editFlow,
        parameterState = holders.parameterState,
        screenDialogs = holders.screenDialogs,
        historySession = holders.historySession,
        historyManager = env.historyManager,
        historyFilter = snapshots.historyFilter,
        pagedHistory = snapshots.pagedHistory,
        historyTotalCount = snapshots.historyTotalCount,
        recentHistory = snapshots.recentHistory,
        displayedFavorite = snapshots.displayedFavorite,
        onExit = actions::exit,
    )
}
