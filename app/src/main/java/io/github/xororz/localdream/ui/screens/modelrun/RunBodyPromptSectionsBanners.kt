package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import androidx.compose.runtime.Composable

/** Model-loading status banner section of the prompt page. */
@Composable
internal fun RunBodyPromptSectionsLoadingBanner(
    visible: Boolean,
) {
    ModelLoadingBanner(visible = visible)
}

/** Dismissible generation-error banner section of the prompt page. */
@Composable
internal fun RunBodyPromptSectionsErrorBanner(
    message: String?,
    onDismiss: () -> Unit,
) {
    GenerationErrorBanner(
        message = message,
        onDismiss = onDismiss,
    )
}

/** Generation progress card section of the prompt page, including its stop action. */
@Composable
internal fun RunBodyPromptSectionsProgressCard(
    state: GenerationProgressUiState,
    intermediatePreview: Bitmap?,
    onStop: () -> Unit,
) {
    GenerationProgressCard(
        state = state,
        intermediatePreview = intermediatePreview,
        onStop = onStop,
    )
}
