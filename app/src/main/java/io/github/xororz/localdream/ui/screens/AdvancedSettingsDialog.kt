package io.github.xororz.localdream.ui.screens

import androidx.compose.runtime.Composable
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.ui.screens.advancedsettings.AdvancedSettingsDialogContent
import io.github.xororz.localdream.ui.screens.advancedsettings.AdvancedSettingsDialogFrame

/**
 * The generation-parameter dialog opened from the prompt page. Pure UI: every
 * state mutation is routed back through callbacks so the screen keeps ownership
 * of parameter state and persistence.
 */
@Composable
internal fun AdvancedSettingsDialog(
    isSdxl: Boolean,
    isDit: Boolean = false,
    runOnCpu: Boolean,
    useImg2img: Boolean,
    isRunning: Boolean,
    aspectRatio: String,
    availableResolutions: List<Resolution>,
    currentWidth: Int,
    currentHeight: Int,
    scheduler: String,
    steps: Float,
    cfg: Float,
    useOpenCL: Boolean,
    batchCounts: Int,
    denoiseStrength: Float,
    seed: String,
    returnedSeed: Long?,
    onAspectRatioSelected: (String) -> Unit,
    onCustomAspectRatioClick: () -> Unit,
    onResolutionSelected: (Resolution) -> Unit,
    onDitWidthChange: (Float) -> Unit = {},
    onDitHeightChange: (Float) -> Unit = {},
    onSchedulerChange: (String) -> Unit,
    onStepsChange: (Float) -> Unit,
    onCfgChange: (Float) -> Unit,
    onSizeChange: (Float) -> Unit,
    onCpuSelected: () -> Unit,
    onGpuSelected: () -> Unit,
    onBatchCountsChange: (Float) -> Unit,
    onDenoiseStrengthChange: (Float) -> Unit,
    onSeedChange: (String) -> Unit,
    onUseLastSeed: () -> Unit,
    onImportFromClipboard: () -> Unit,
    onShare: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    AdvancedSettingsDialogFrame(
        onImportFromClipboard = onImportFromClipboard,
        onShare = onShare,
        onReset = onReset,
        onDismiss = onDismiss,
    ) {
        AdvancedSettingsDialogContent(
            isSdxl = isSdxl,
            isDit = isDit,
            runOnCpu = runOnCpu,
            useImg2img = useImg2img,
            isRunning = isRunning,
            aspectRatio = aspectRatio,
            availableResolutions = availableResolutions,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            scheduler = scheduler,
            steps = steps,
            cfg = cfg,
            useOpenCL = useOpenCL,
            batchCounts = batchCounts,
            denoiseStrength = denoiseStrength,
            seed = seed,
            returnedSeed = returnedSeed,
            onAspectRatioSelected = onAspectRatioSelected,
            onCustomAspectRatioClick = onCustomAspectRatioClick,
            onResolutionSelected = onResolutionSelected,
            onDitWidthChange = onDitWidthChange,
            onDitHeightChange = onDitHeightChange,
            onSchedulerChange = onSchedulerChange,
            onStepsChange = onStepsChange,
            onCfgChange = onCfgChange,
            onSizeChange = onSizeChange,
            onCpuSelected = onCpuSelected,
            onGpuSelected = onGpuSelected,
            onBatchCountsChange = onBatchCountsChange,
            onDenoiseStrengthChange = onDenoiseStrengthChange,
            onSeedChange = onSeedChange,
            onUseLastSeed = onUseLastSeed,
        )
    }
}
