package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable

/**
 * Explicit-parameter wiring for the result-page report confirmation, parameter
 * dialog and preview overlay. State stays in [RunFlowResultStateHolder];
 * result actions delegate to [RunRootActions].
 */
@Composable
internal fun RunRootResultOverlaysHost(state: RunRootState, actions: RunRootActions) {
    val env = state.env
    val holders = state.holders
    val resultState = holders.resultState
    RunFlowResultOverlays(
        reportVisible = resultState.showReportDialog,
        parametersVisible = resultState.showParametersDialog,
        previewVisible = resultState.isPreviewMode,
        bitmap = resultState.currentImage,
        params = resultState.generationParams,
        paramsModelId = resultState.generationParamsModelId,
        modelName = env.model?.name ?: "",
        useImg2img = holders.core.useImg2img,
        reportSuccessMessage = env.messages.reportSuccess,
        reportFailedMessage = env.messages.reportFailed,
        onDismissReport = holders.resultFlow::dismissReportDialog,
        onShareParams = actions::shareCurrentResult,
        onSendToImg2img = actions::sendCurrentResultToImg2img,
        onReproduce = actions::reproduceCurrentResult,
        onDismissParameters = holders.resultFlow::dismissParametersDialog,
        onDismissPreview = holders.resultFlow::dismissPreview,
    )
}

/**
 * Explicit-parameter wiring for the UltraFix result-action dialogs (readiness
 * guidance, local-image import and parameter confirmation). Geometry comes
 * from the pure [resolveRunRootUltrafixGeometry] rule shared with the import
 * window check in [RunRootActions].
 */
@Composable
internal fun RunRootFlowUltrafixDialogsHost(state: RunRootState, actions: RunRootActions) {
    val holders = state.holders
    val snapshots = state.snapshots
    val resultState = holders.resultState
    val parameterState = holders.parameterState
    val geometry = resolveRunRootUltrafixGeometry(snapshots.currentWidth, snapshots.currentHeight)
    RunFlowUltrafixDialogs(
        readiness = holders.ultrafixReadiness,
        currentCfg = snapshots.cfg,
        showGuidance = resultState.showUltrafixGuidanceDialog,
        showImport = resultState.showUltrafixImportDialog,
        showConfirm = resultState.showUltrafixConfirmDialog,
        sourceBitmap = resultState.currentImage,
        canvasSize = geometry.canvasSize,
        tileSize = geometry.tileSize,
        ultrafixSteps = snapshots.ultrafixSteps,
        ultrafixDenoiseSteps = snapshots.ultrafixDenoiseSteps,
        ultrafixQualityDenoise = snapshots.ultrafixQualityDenoise,
        promptText = holders.promptField.text,
        negativePromptText = holders.negativePromptField.text,
        onApplyRecommended = actions::applyUltrafixRecommended,
        onDismissGuidance = holders.resultFlow::dismissUltrafixGuidanceDialog,
        onDismissImport = holders.resultFlow::dismissUltrafixImportDialog,
        onImportConfirmed = actions::confirmUltrafixImport,
        onStepsChange = parameterState::onUltrafixStepsChange,
        onDenoiseStepsChange = parameterState::onUltrafixDenoiseStepsChange,
        onQualityDenoiseChange = parameterState::onUltrafixQualityDenoiseChange,
        onRestoreDefaults = parameterState::restoreUltrafixDefaults,
        onConfirm = actions::confirmUltrafix,
        onDismissConfirm = holders.resultFlow::dismissUltrafixConfirmDialog,
    )
}
