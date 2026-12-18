package io.github.xororz.localdream.ui.screens.models

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.components.BlockingProgressOverlay
import io.github.xororz.localdream.ui.components.SmoothCircularWavyProgressIndicator
import io.github.xororz.localdream.ui.screens.formatBytes

/** Blocking progress overlay shown while a custom model is converted or extracted. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ModelConversionOverlay(
    isConverting: Boolean,
    conversionProgress: String,
    extractByteProgress: ExtractByteProgress?,
) {
    BlockingProgressOverlay(visible = isConverting) {
        if (extractByteProgress != null) {
            SmoothCircularWavyProgressIndicator(
                progress = extractByteProgress.fraction,
                modifier = Modifier.size(72.dp),
            )
            Text(
                text = "${(extractByteProgress.fraction * 100).toInt()}%  ${formatBytes(extractByteProgress.extractedBytes)}",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            ContainedLoadingIndicator()
            Text(
                text = if (conversionProgress.isNotEmpty()) {
                    conversionProgress
                } else {
                    stringResource(R.string.converting)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
