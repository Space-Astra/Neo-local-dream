package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable

/** Parameter summary chip row, converting the fractional step value for display. */
@Composable
internal fun RunBodyPromptSectionsParameterSummary(
    isFixedCanvas: Boolean,
    aspectRatio: String,
    width: Int,
    height: Int,
    steps: Float,
    cfg: Float,
    batchCounts: Int,
    denoiseStrength: Float,
    useImg2img: Boolean,
    seed: String,
    scheduler: String,
    enabled: Boolean,
    onParameterChipClick: (QuickParameterField) -> Unit,
) {
    ParameterSummaryChips(
        isFixedCanvas = isFixedCanvas,
        aspectRatio = aspectRatio,
        width = width,
        height = height,
        steps = promptSummarySteps(steps),
        cfg = cfg,
        batchCounts = batchCounts,
        denoiseStrength = denoiseStrength,
        useImg2img = useImg2img,
        seed = seed,
        scheduler = scheduler,
        enabled = enabled,
        onChipClick = onParameterChipClick,
    )
}
