package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.theme.Motion

/** Generate button that clears focus before starting and swaps the label for a spinner while busy. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RunBodyPromptSectionsGenerateButton(
    serviceInProgress: Boolean,
    isRunning: Boolean,
    isUpscaling: Boolean,
    isUltrafixPreparing: Boolean,
    backendReady: Boolean,
    isCheckingBackend: Boolean,
    hasPendingImage: Boolean,
    imageEncodeDone: Boolean,
    onGenerate: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val buttonState = derivePromptGenerateButtonUiState(
        serviceProgress = serviceInProgress,
        isRunning = isRunning,
        isUpscaling = isUpscaling,
        isUltrafixPreparing = isUltrafixPreparing,
        backendReady = backendReady,
        isCheckingBackend = isCheckingBackend,
        hasPendingImage = hasPendingImage,
        imageEncodeDone = imageEncodeDone,
    )
    Button(
        onClick = {
            focusManager.clearFocus()
            onGenerate()
        },
        enabled = buttonState.enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
    ) {
        AnimatedContent(
            targetState = buttonState.loading,
            transitionSpec = {
                (
                    fadeIn(animationSpec = tween(Motion.DurationShort)) + scaleIn(
                        initialScale = 0.8f,
                        animationSpec = tween(Motion.DurationShort),
                    )
                    )
                    .togetherWith(
                        fadeOut(animationSpec = tween(Motion.DurationShort)) + scaleOut(
                            targetScale = 0.8f,
                            animationSpec = tween(Motion.DurationShort),
                        ),
                    )
            },
            label = "GenerateButtonContent",
        ) { isLoading ->
            if (isLoading) {
                LoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(stringResource(R.string.generate_image))
            }
        }
    }
}
