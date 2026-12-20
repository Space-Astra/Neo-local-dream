package io.github.xororz.localdream.ui.screens.modelrun

import kotlin.math.roundToInt

/** Image-edit entry behaviour shown in the prompt settings card header. */
internal enum class PromptEditEntryMode {
    HIDDEN,
    BASE_IMAGE_PICKER,
    REFERENCE_MENU,
}

/**
 * Decides how the prompt header's image-edit entry behaves: hidden unless
 * img2img is enabled; native edit models open the base/reference menu, while
 * plain img2img picks a base image directly.
 */
internal fun resolvePromptEditEntryMode(
    useImg2img: Boolean,
    supportsReferenceEditing: Boolean,
): PromptEditEntryMode = when {
    !useImg2img -> PromptEditEntryMode.HIDDEN
    supportsReferenceEditing -> PromptEditEntryMode.REFERENCE_MENU
    else -> PromptEditEntryMode.BASE_IMAGE_PICKER
}

/** Token counter text and visibility beside a prompt field label. */
internal data class PromptCountUiState(
    val countLabel: String,
    val showCount: Boolean,
)

/**
 * Derives the prompt counter from the field state. The counter is only shown
 * once the field has any text (whitespace counts as content); `max == 0` means
 * the tokenizer reported no upper bound and is rendered as infinity.
 */
internal fun derivePromptCountUiState(
    text: String,
    count: Int,
    max: Int,
): PromptCountUiState = PromptCountUiState(
    countLabel = if (max == 0) "$count/∞" else "$count/$max",
    showCount = text.isNotEmpty(),
)

/** Enabled and in-flight indicators of the prompt page's Generate button. */
internal data class PromptGenerateButtonUiState(
    val enabled: Boolean,
    val loading: Boolean,
)

/**
 * Derives the Generate button state: enabled follows [canStartGeneration]
 * (reusing the shared generation gate), while the spinner replaces the label
 * whenever a generation or upscale service is in flight.
 */
internal fun derivePromptGenerateButtonUiState(
    serviceProgress: Boolean,
    isRunning: Boolean,
    isUpscaling: Boolean,
    isUltrafixPreparing: Boolean,
    backendReady: Boolean,
    isCheckingBackend: Boolean,
    hasPendingImage: Boolean,
    imageEncodeDone: Boolean,
): PromptGenerateButtonUiState = PromptGenerateButtonUiState(
    enabled = canStartGeneration(
        serviceProgress = serviceProgress,
        isRunning = isRunning,
        isUpscaling = isUpscaling,
        isUltrafixPreparing = isUltrafixPreparing,
        backendReady = backendReady,
        isCheckingBackend = isCheckingBackend,
        hasPendingImage = hasPendingImage,
        imageEncodeDone = imageEncodeDone,
    ),
    loading = serviceProgress || isUpscaling,
)

/** Step count shown in the prompt page's parameter summary chips. */
internal fun promptSummarySteps(steps: Float): Int = steps.roundToInt()
