package io.github.xororz.localdream.ui.screens.advancedsettings

import androidx.compose.runtime.Composable
import io.github.xororz.localdream.data.Resolution

@Composable
internal fun AdvancedSettingsDialogContent(
    isSdxl: Boolean,
    isDit: Boolean,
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
    onDitWidthChange: (Float) -> Unit,
    onDitHeightChange: (Float) -> Unit,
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
) {
    // On SDXL the aspect ratio is inpaint-based padding, so it needs the VAE
    // encoder that --no_img2img skips. DiT models get width and height directly.
    if (shouldShowAspectRatioSection(isSdxl = isSdxl, useImg2img = useImg2img)) {
        AspectRatioSection(
            aspectRatio = aspectRatio,
            isRunning = isRunning,
            onAspectRatioSelected = onAspectRatioSelected,
            onCustomAspectRatioClick = onCustomAspectRatioClick,
        )
    }
    if (isDit) {
        DitSizeSection(
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            isRunning = isRunning,
            onDitWidthChange = onDitWidthChange,
            onDitHeightChange = onDitHeightChange,
        )
    }
    if (
        shouldShowResolutionSection(
            runOnCpu = runOnCpu,
            isSdxl = isSdxl,
            isDit = isDit,
            availableResolutionCount = availableResolutions.size,
        )
    ) {
        ResolutionSection(
            availableResolutions = availableResolutions,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            isRunning = isRunning,
            onResolutionSelected = onResolutionSelected,
        )
    }

    SchedulerSection(
        scheduler = scheduler,
        onSchedulerChange = onSchedulerChange,
    )
    StepsSection(steps = steps, onStepsChange = onStepsChange)
    CfgSection(cfg = cfg, onCfgChange = onCfgChange)

    // The free 128-512 slider belongs to SD1.5 CPU. SDXL MNN also runs on
    // CPU/GPU but renders on the fixed 1024 canvas, so it must not be offered a
    // range it cannot use. The runtime picker below stays for both.
    if (shouldShowCpuImageSizeSection(runOnCpu = runOnCpu, isSdxl = isSdxl)) {
        CpuImageSizeSection(
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            onSizeChange = onSizeChange,
        )
    }
    if (runOnCpu) {
        RuntimeSection(
            useOpenCL = useOpenCL,
            onCpuSelected = onCpuSelected,
            onGpuSelected = onGpuSelected,
        )
    }

    BatchCountsSection(
        batchCounts = batchCounts,
        onBatchCountsChange = onBatchCountsChange,
    )
    if (useImg2img) {
        DenoiseStrengthSection(
            denoiseStrength = denoiseStrength,
            onDenoiseStrengthChange = onDenoiseStrengthChange,
        )
    }

    SeedSection(
        seed = seed,
        returnedSeed = returnedSeed,
        onSeedChange = onSeedChange,
        onUseLastSeed = onUseLastSeed,
    )
}
