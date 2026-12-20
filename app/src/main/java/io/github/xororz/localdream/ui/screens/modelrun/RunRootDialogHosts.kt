package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.components.BlockingProgressOverlay
import io.github.xororz.localdream.ui.screens.UpscalerPickerFlow

/**
 * Explicit-parameter wiring for the parameter panels and dialogs host:
 * advanced settings, quick edit, share/import and the reset/resolution/GPU
 * confirms. State stays in the dialog, parameter and share holders.
 */
@Composable
internal fun RunRootParameterDialogsHost(state: RunRootState, actions: RunRootActions) {
    val env = state.env
    val holders = state.holders
    val snapshots = state.snapshots
    RunScreenParameterDialogsHost(
        dialogs = holders.dialogsState,
        holder = holders.screenDialogs,
        parameterState = holders.parameterState,
        shareParamsHolder = holders.shareParamsHolder,
        isSdxl = env.traits.usesFixedCanvas,
        isDit = env.traits.isDit,
        runOnCpu = env.traits.runOnCpu,
        useImg2img = holders.core.useImg2img,
        isRunning = snapshots.isRunning,
        returnedSeed = snapshots.returnedSeed,
        modelDefaults = env.model?.defaults,
        onClearImg2imgState = actions::clearImg2imgState,
        onRestartBackendForResolution = actions::restartBackendForResolution,
        onImportFromClipboard = actions::importFromClipboard,
        onShare = actions::openLiveShare,
    )
}

/**
 * Explicit-parameter wiring for the upscaler picker. Connected-device runs
 * list the host's installed upscalers lazily; local runs keep the repository.
 */
@Composable
internal fun RunRootUpscalerDialogHost(state: RunRootState, actions: RunRootActions) {
    val env = state.env
    val holders = state.holders
    if (holders.resultState.showUpscalerDialog) {
        UpscalerPickerFlow(
            modelId = env.modelId,
            upscalerRepository = env.upscalerRepository,
            upscalerPreferences = env.upscalerPreferences,
            upscalersOverride = runRootRemoteUpscalersOverride(
                isRemote = env.isRemote,
                remoteUpscalers = { env.remoteRepository.remoteUpscalers() },
            ),
            onDismiss = holders.resultFlow::dismissUpscalerDialog,
            onUpscalerConfirmed = actions::onUpscalerConfirmed,
        )
    }
}

/** Blocking progress overlays for upscaling and UltraFix preparation. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RunRootBlockingOverlaysHost(state: RunRootState) {
    val resultState = state.holders.resultState
    BlockingProgressOverlay(visible = resultState.isUpscaling) {
        ContainedLoadingIndicator()
        Text(
            text = stringResource(R.string.upscaling_image),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    BlockingProgressOverlay(visible = resultState.isUltrafixPreparing) {
        ContainedLoadingIndicator()
        Text(
            text = stringResource(R.string.ultrafix_preparing),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Explicit-parameter wiring for the history and reproduce dialogs host:
 * history filter/detail/delete/batch dialogs and the reproduce-parameter
 * dialog. Detail actions stay idle only while generation and result actions
 * are idle, via the pure [isRunRootHistoryDetailIdle] rule.
 */
@Composable
internal fun RunRootHistoryDialogsHost(state: RunRootState, actions: RunRootActions) {
    val env = state.env
    val holders = state.holders
    val snapshots = state.snapshots
    RunScreenHistoryDialogsHost(
        dialogs = holders.dialogsState,
        holder = holders.screenDialogs,
        historyState = holders.historyState,
        historySession = holders.historySession,
        resultFlow = holders.resultFlow,
        knownModelIds = env.knownModelIds,
        knownSchedulers = env.knownSchedulers,
        knownSizes = env.knownSizes,
        detailIdle = isRunRootHistoryDetailIdle(
            isRunning = snapshots.isRunning,
            resultActionsIdle = holders.resultState.resultActionsIdle,
        ),
        modelRunOnCpu = env.model?.runOnCpu,
        isRemote = env.isRemote,
        remoteHasUpscalers = env.remoteHasUpscalers,
        useImg2img = holders.core.useImg2img,
        modelIsSdxl = env.traits.isSdxl,
        cfg = snapshots.cfg,
        canvasWidth = snapshots.currentWidth,
        canvasHeight = snapshots.currentHeight,
        onSendBitmapToImg2img = actions::sendBitmapToImg2img,
        onShareParams = actions::openShareParams,
        onApplyReproducedParams = actions::applyReproducedParams,
        onScrollToPrompt = actions::scrollToPrompt,
    )
}
