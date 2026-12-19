package io.github.xororz.localdream.ui.screens.crop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/** Measured placeholder shown while the preview bitmap or frame is not ready. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CropEditorViewportPlaceholder(
    isLoading: Boolean,
    onViewportSizeChanged: (IntSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnViewportSizeChanged by rememberUpdatedState(onViewportSizeChanged)
    // The viewport must still be measured while the image decodes
    // (or when it failed) so a successful decode has a frame ready.
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { currentOnViewportSizeChanged(it.size) },
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            ContainedLoadingIndicator()
        }
    }
}

/** Blocking loading indicator shown while the crop PNG is being encoded. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CropEditorProcessingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        ContainedLoadingIndicator()
    }
}

/** Bottom gesture hint over the crop viewport. */
@Composable
fun CropEditorHint(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Text(
            text = stringResource(R.string.crop_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

/** Error card shown in place of the viewport content when decoding/cropping fails. */
@Composable
fun CropEditorErrorOverlay(
    message: String?,
    modifier: Modifier = Modifier,
) {
    val error = message ?: return
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
            ),
        ) {
            Text(
                text = error,
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}
