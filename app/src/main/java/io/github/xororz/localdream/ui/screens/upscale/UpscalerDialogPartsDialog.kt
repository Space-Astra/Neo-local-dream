package io.github.xororz.localdream.ui.screens.upscale

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DownloadProgress
import io.github.xororz.localdream.data.UpscalerModel

/** Dialog shell: title, model list with scale selector, and cancel/confirm actions. */
@Composable
fun UpscalerDialogPartsDialog(
    upscalers: List<UpscalerModel>,
    selectedUpscalerId: String?,
    selectedScale: Int,
    downloadingUpscalerId: String?,
    downloadProgress: DownloadProgress?,
    onDismiss: () -> Unit,
    onSelectUpscaler: (String) -> Unit,
    onSelectScale: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDownload: (UpscalerModel) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_upscaler_model)) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(upscalers) { upscaler ->
                    UpscalerDialogPartsModelCard(
                        upscaler = upscaler,
                        isSelected = upscaler.id == selectedUpscalerId,
                        isDownloading = upscaler.id == downloadingUpscalerId,
                        downloadProgress = upscalerDialogCardProgress(
                            upscalerId = upscaler.id,
                            downloadingUpscalerId = downloadingUpscalerId,
                            downloadProgress = downloadProgress,
                        ),
                        onSelect = { onSelectUpscaler(upscaler.id) },
                        onDownload = { onDownload(upscaler) },
                    )
                }
                item {
                    UpscalerDialogPartsScaleSelector(
                        selectedScale = selectedScale,
                        onSelectScale = onSelectScale,
                    )
                }
            }
        },
        confirmButton = {
            UpscalerDialogPartsActions(
                confirmEnabled = selectedUpscalerId != null,
                onDismiss = onDismiss,
                onConfirm = onConfirm,
            )
        },
    )
}
