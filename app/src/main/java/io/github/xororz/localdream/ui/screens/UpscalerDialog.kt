package io.github.xororz.localdream.ui.screens

import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DownloadProgress
import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.ui.screens.upscale.UpscalerDialogPartsDialog
import io.github.xororz.localdream.ui.screens.upscale.UpscalerDialogPartsModelCard
import io.github.xororz.localdream.ui.screens.upscale.UpscalerDialogPartsScaleSelector
import io.github.xororz.localdream.utils.UPSCALER_NATIVE_SCALE

/**
 * Upscaler picker with download handling. Tracks ModelDownloadService state for
 * in-dialog progress, persists the confirmed choice under
 * "<modelId>_selected_upscaler", and only invokes [onUpscalerConfirmed] for a
 * model that is already downloaded.
 *
 * [upscalersOverride] replaces the local repository's list (connected-device
 * mode: the host's installed upscalers, always isDownloaded = true, so the
 * download path is unreachable).
 */
@Composable
fun UpscalerPickerFlow(
    modelId: String,
    upscalerRepository: UpscalerRepository,
    upscalerPreferences: SharedPreferences,
    onDismiss: () -> Unit,
    onUpscalerConfirmed: (UpscalerModel, Int) -> Unit,
    upscalersOverride: List<UpscalerModel>? = null,
) {
    val context = LocalContext.current
    val msgDownloadDone = stringResource(R.string.download_done)
    val msgErrorDownloadFailed = stringResource(R.string.error_download_failed)
    val msgDownloadModelFirst = stringResource(R.string.download_model_first)

    LaunchedEffect(Unit) {
        if (upscalersOverride == null) upscalerRepository.ensureLoaded()
    }
    val upscalers = upscalersOverride ?: upscalerRepository.upscalers
    var tempSelectedUpscalerId by remember {
        mutableStateOf(upscalerPreferences.getString("${modelId}_selected_upscaler", null))
    }
    var tempSelectedScale by remember {
        mutableStateOf(
            upscalerPreferences.getInt("${modelId}_upscale_scale", UPSCALER_NATIVE_SCALE),
        )
    }
    var downloadingUpscalerId by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf<DownloadProgress?>(null) }

    LaunchedEffect(Unit) {
        ModelDownloadService.downloadState.collect { state ->
            when (state) {
                is ModelDownloadService.DownloadState.Downloading -> {
                    val upscaler =
                        upscalerRepository.upscalers.find { it.id == state.modelId }
                    if (upscaler != null) {
                        downloadingUpscalerId = upscaler.id
                        downloadProgress = DownloadProgress(
                            progress = state.progress,
                            downloadedBytes = state.downloadedBytes,
                            totalBytes = state.totalBytes,
                        )
                    }
                }

                is ModelDownloadService.DownloadState.Success -> {
                    upscalerRepository.refreshUpscalerState(state.modelId)
                    downloadingUpscalerId = null
                    downloadProgress = null
                    Toast.makeText(
                        context,
                        msgDownloadDone,
                        Toast.LENGTH_SHORT,
                    ).show()
                }

                is ModelDownloadService.DownloadState.Error -> {
                    downloadingUpscalerId = null
                    downloadProgress = null
                    Toast.makeText(
                        context,
                        msgErrorDownloadFailed.format(state.message),
                        Toast.LENGTH_SHORT,
                    ).show()
                }

                is ModelDownloadService.DownloadState.Extracting -> {
                    val upscaler =
                        upscalerRepository.upscalers.find { it.id == state.modelId }
                    if (upscaler != null) {
                        downloadingUpscalerId = upscaler.id
                        downloadProgress = null // Indeterminate progress during extraction
                    }
                }

                is ModelDownloadService.DownloadState.Idle -> {
                    if (downloadingUpscalerId != null && downloadProgress == null) {
                        downloadingUpscalerId = null
                    }
                }
            }
        }
    }

    UpscalerSelectDialog(
        upscalers = upscalers,
        selectedUpscalerId = tempSelectedUpscalerId,
        selectedScale = tempSelectedScale,
        downloadingUpscalerId = downloadingUpscalerId,
        downloadProgress = downloadProgress,
        onDismiss = onDismiss,
        onSelectUpscaler = { upscalerId ->
            tempSelectedUpscalerId = upscalerId
        },
        onSelectScale = { scale ->
            tempSelectedScale = scale
        },
        onConfirm = {
            val selectedUpscaler =
                upscalers.find { it.id == tempSelectedUpscalerId }
            if (selectedUpscaler != null && selectedUpscaler.isDownloaded) {
                upscalerPreferences.edit {
                    putString("${modelId}_selected_upscaler", selectedUpscaler.id)
                    putInt("${modelId}_upscale_scale", tempSelectedScale)
                }
                onUpscalerConfirmed(selectedUpscaler, tempSelectedScale)
            } else if (selectedUpscaler != null) {
                Toast.makeText(
                    context,
                    msgDownloadModelFirst,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onDownload = { upscaler ->
            downloadingUpscalerId = upscaler.id
            downloadProgress = null
            upscaler.startDownload(context)
        },
    )
}

/** Dialog listing upscaler models with scale selection and cancel/confirm actions. */
@Composable
fun UpscalerSelectDialog(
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
    UpscalerDialogPartsDialog(
        upscalers = upscalers,
        selectedUpscalerId = selectedUpscalerId,
        selectedScale = selectedScale,
        downloadingUpscalerId = downloadingUpscalerId,
        downloadProgress = downloadProgress,
        onDismiss = onDismiss,
        onSelectUpscaler = onSelectUpscaler,
        onSelectScale = onSelectScale,
        onConfirm = onConfirm,
        onDownload = onDownload,
    )
}

/** Connected button group for picking the target upscale ratio. */
@Composable
fun UpscaleScaleSelector(
    selectedScale: Int,
    onSelectScale: (Int) -> Unit,
) {
    UpscalerDialogPartsScaleSelector(
        selectedScale = selectedScale,
        onSelectScale = onSelectScale,
    )
}

/** Card for one upscaler model; presentation lives in the dialog parts file. */
@Composable
fun UpscalerModelCard(
    upscaler: UpscalerModel,
    isSelected: Boolean,
    isDownloading: Boolean,
    downloadProgress: DownloadProgress?,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
) {
    UpscalerDialogPartsModelCard(
        upscaler = upscaler,
        isSelected = isSelected,
        isDownloading = isDownloading,
        downloadProgress = downloadProgress,
        onSelect = onSelect,
        onDownload = onDownload,
    )
}
