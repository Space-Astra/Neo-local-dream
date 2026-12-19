package io.github.xororz.localdream.ui.screens.advancedsettings

import io.github.xororz.localdream.data.DitResolution
import kotlin.math.roundToInt

internal val ASPECT_RATIO_PRESETS = listOf("1:1", "3:4", "4:3")

internal val SCHEDULER_BASE_OPTIONS = listOf(
    "dpm" to "DPM++ 2M",
    "dpm_sde" to "DPM++ 2M SDE",
    "euler_a" to "Euler A",
    "euler" to "Euler",
    "lcm" to "LCM",
)

internal data class AdvancedSliderSpec(
    val range: ClosedFloatingPointRange<Float>,
    val steps: Int,
)

internal val DIT_SIZE_SLIDER = AdvancedSliderSpec(
    range = DitResolution.MIN_SIZE.toFloat()..DitResolution.MAX_SIZE.toFloat(),
    steps = DitResolution.SLIDER_STEPS,
)

internal val STEPS_SLIDER = AdvancedSliderSpec(range = 1f..50f, steps = 48)
internal val CFG_SLIDER = AdvancedSliderSpec(range = 1f..30f, steps = 57)
internal val CPU_IMAGE_SIZE_SLIDER = AdvancedSliderSpec(range = 128f..512f, steps = 5)
internal val BATCH_COUNT_SLIDER = AdvancedSliderSpec(range = 1f..10f, steps = 8)
internal val DENOISE_SLIDER = AdvancedSliderSpec(range = 0f..1f, steps = 99)

internal enum class ConnectedButtonPosition {
    LEADING,
    MIDDLE,
    TRAILING,
}

internal data class SchedulerSelection(
    val baseId: String,
    val karras: Boolean,
) {
    val karrasSupported: Boolean get() = baseId != "lcm"
    val karrasEnabled: Boolean get() = karras && karrasSupported

    fun withKarras(enabled: Boolean): String = if (enabled) "${baseId}_karras" else baseId

    fun withBase(nextBaseId: String): String {
        val nextKarras = karras && nextBaseId != "lcm"
        return if (nextKarras) "${nextBaseId}_karras" else nextBaseId
    }
}

internal fun parseSchedulerSelection(scheduler: String): SchedulerSelection {
    val baseId = scheduler.removeSuffix("_karras")
    return SchedulerSelection(
        baseId = baseId,
        karras = scheduler.endsWith("_karras"),
    )
}

internal fun connectedButtonPosition(index: Int, lastIndex: Int): ConnectedButtonPosition = when (index) {
    0 -> ConnectedButtonPosition.LEADING
    lastIndex -> ConnectedButtonPosition.TRAILING
    else -> ConnectedButtonPosition.MIDDLE
}

/** Aspect presets keep their middle shape because the custom button is the trailing one. */
internal fun aspectRatioPresetPosition(index: Int): ConnectedButtonPosition = if (index == 0) {
    ConnectedButtonPosition.LEADING
} else {
    ConnectedButtonPosition.MIDDLE
}

internal fun isCustomAspectRatio(
    aspectRatio: String,
    presets: List<String> = ASPECT_RATIO_PRESETS,
): Boolean = aspectRatio !in presets

internal fun shouldShowAspectRatioSection(isSdxl: Boolean, useImg2img: Boolean): Boolean = isSdxl && useImg2img

internal fun shouldShowResolutionSection(
    runOnCpu: Boolean,
    isSdxl: Boolean,
    isDit: Boolean,
    availableResolutionCount: Int,
): Boolean = !runOnCpu && !isSdxl && !isDit && availableResolutionCount > 0

internal fun shouldShowCpuImageSizeSection(runOnCpu: Boolean, isSdxl: Boolean): Boolean = runOnCpu && !isSdxl

internal fun stepsSummaryValue(steps: Float): Int = steps.roundToInt()

internal fun formatCfgScale(cfg: Float): String = "CFG Scale: %.1f".format(cfg)

internal fun formatDenoiseStrength(denoiseStrength: Float): String = "[img2img]Denoise Strength: %.2f".format(denoiseStrength)

internal fun hasClearableSeed(seed: String): Boolean = seed.isNotEmpty()
