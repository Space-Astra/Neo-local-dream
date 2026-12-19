package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import io.github.xororz.localdream.ui.screens.UltrafixImportDialog

/**
 * UltraFix result-action dialogs: readiness guidance, local-image import and
 * parameter confirmation. All state is supplied explicitly by the run screen;
 * parameter writes and import effects stay with the caller's callbacks.
 */
@Composable
internal fun RunFlowUltrafixDialogs(
    readiness: UltrafixReadiness,
    currentCfg: Float,
    showGuidance: Boolean,
    showImport: Boolean,
    showConfirm: Boolean,
    sourceBitmap: Bitmap?,
    canvasSize: Int,
    tileSize: Int,
    ultrafixSteps: Float,
    ultrafixDenoiseSteps: Int,
    ultrafixQualityDenoise: Boolean,
    promptText: String,
    negativePromptText: String,
    onApplyRecommended: () -> Unit,
    onDismissGuidance: () -> Unit,
    onDismissImport: () -> Unit,
    onImportConfirmed: (Bitmap) -> Unit,
    onStepsChange: (Float) -> Unit,
    onDenoiseStepsChange: (Int) -> Unit,
    onQualityDenoiseChange: (Boolean) -> Unit,
    onRestoreDefaults: () -> Unit,
    onConfirm: () -> Unit,
    onDismissConfirm: () -> Unit,
) {
    if (showGuidance) {
        UltrafixGuidanceDialog(
            readiness = readiness,
            currentCfg = currentCfg,
            onApplyRecommended = onApplyRecommended,
            onDismiss = onDismissGuidance,
        )
    }

    if (showImport) {
        UltrafixImportDialog(
            tileSize = tileSize,
            onDismiss = onDismissImport,
            onConfirm = onImportConfirmed,
        )
    }

    if (showConfirm) {
        UltrafixConfirmDialog(
            sourceWidth = sourceBitmap?.width ?: 0,
            sourceHeight = sourceBitmap?.height ?: 0,
            canvasSize = canvasSize,
            ultrafixSteps = ultrafixSteps,
            ultrafixDenoiseSteps = ultrafixDenoiseSteps,
            ultrafixQualityDenoise = ultrafixQualityDenoise,
            promptText = promptText,
            negativePromptText = negativePromptText,
            onStepsChange = onStepsChange,
            onDenoiseStepsChange = onDenoiseStepsChange,
            onQualityDenoiseChange = onQualityDenoiseChange,
            onRestoreDefaults = onRestoreDefaults,
            onConfirm = onConfirm,
            onDismiss = onDismissConfirm,
        )
    }
}
