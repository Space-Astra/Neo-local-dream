package io.github.xororz.localdream.ui.screens.upscale

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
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
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.ui.screens.UpscalerSelectDialog
import io.github.xororz.localdream.utils.UPSCALER_NATIVE_SCALE
import io.github.xororz.localdream.utils.performUpscale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Upscaler model/scale picker plus download indicators and the confirm handler
 * that runs the upscale on the screen-owned [scope] (so closing the dialog does
 * not cancel the running upscale).
 */
@Composable
fun UpscaleRunDialog(
    upscalers: List<UpscalerModel>,
    upscalerRepository: UpscalerRepository,
    modelId: String,
    upscalerPreferences: SharedPreferences,
    selectedBitmap: Bitmap?,
    isRemote: Boolean,
    remoteRepository: RemoteRepository,
    backendHost: String,
    scope: CoroutineScope,
    onDismiss: () -> Unit,
    onUpscalingChange: (Boolean) -> Unit,
    onUpscaled: (Bitmap) -> Unit,
    onResultReady: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val msgDownloadDone = stringResource(R.string.download_done)
    val msgErrorDownloadFailed = stringResource(R.string.error_download_failed)
    val msgDownloadModelFirst = stringResource(R.string.download_model_first)
    val msgBackendFailed = stringResource(R.string.backend_failed)
    val msgUpscaleFailed = stringResource(R.string.upscale_failed)

    var tempSelectedUpscalerId by remember {
        mutableStateOf(upscalerPreferences.getString(upscalerSelectedKey(modelId), null))
    }
    var tempSelectedScale by remember {
        mutableStateOf(
            upscalerPreferences.getInt(upscaleScaleKey(modelId), UPSCALER_NATIVE_SCALE),
        )
    }
    var downloadUi by remember { mutableStateOf(UpscalerDownloadUiState()) }

    LaunchedEffect(Unit) {
        ModelDownloadService.downloadState.collect { state ->
            val transition = reduceUpscalerDownload(
                current = downloadUi,
                state = state,
                knownUpscalerIds = upscalerRepository.upscalers.mapTo(mutableSetOf()) { it.id },
            )
            transition.refreshUpscalerId?.let { upscalerId ->
                upscalerRepository.refreshUpscalerState(upscalerId)
            }
            downloadUi = transition.state
            when (val feedback = transition.feedback) {
                is UpscalerDownloadFeedback.Completed -> Toast.makeText(
                    context,
                    msgDownloadDone,
                    Toast.LENGTH_SHORT,
                ).show()

                is UpscalerDownloadFeedback.Failed -> Toast.makeText(
                    context,
                    msgErrorDownloadFailed.format(feedback.message),
                    Toast.LENGTH_SHORT,
                ).show()

                null -> Unit
            }
        }
    }

    UpscalerSelectDialog(
        upscalers = upscalers,
        selectedUpscalerId = tempSelectedUpscalerId,
        selectedScale = tempSelectedScale,
        downloadingUpscalerId = downloadUi.downloadingUpscalerId,
        downloadProgress = downloadUi.downloadProgress,
        onDismiss = onDismiss,
        onSelectUpscaler = { upscalerId ->
            tempSelectedUpscalerId = upscalerId
        },
        onSelectScale = { scale ->
            tempSelectedScale = scale
        },
        onConfirm = {
            val selectedUpscaler = upscalers.find { it.id == tempSelectedUpscalerId }
            when (
                upscalerConfirmAction(
                    hasSelection = selectedUpscaler != null,
                    isDownloaded = selectedUpscaler?.isDownloaded == true,
                )
            ) {
                UpscalerConfirmAction.IGNORE -> Unit

                UpscalerConfirmAction.PROMPT_DOWNLOAD -> Toast.makeText(
                    context,
                    msgDownloadModelFirst,
                    Toast.LENGTH_SHORT,
                ).show()

                UpscalerConfirmAction.PROCEED -> selectedUpscaler?.let { upscaler ->
                    upscalerPreferences.edit {
                        putString(upscalerSelectedKey(modelId), upscaler.id)
                        putInt(upscaleScaleKey(modelId), tempSelectedScale)
                    }
                    onDismiss()

                    val targetScale = tempSelectedScale
                    selectedBitmap?.let { bitmap ->
                        onUpscalingChange(true)
                        scope.launch {
                            try {
                                if (!isRemote) {
                                    val ready = awaitLocalUpscalerReady(modelId)
                                    if (!ready) {
                                        throw IllegalStateException(msgBackendFailed)
                                    }
                                }
                                val resultBitmap = performUpscale(
                                    context = context,
                                    bitmap = bitmap,
                                    upscalerId = upscaler.id,
                                    targetScale = targetScale,
                                    backendHost = backendHost,
                                    remoteUpscalerPath = if (isRemote) {
                                        remoteRepository.upscalerPaths[upscaler.id]
                                    } else {
                                        null
                                    },
                                )
                                onUpscaled(resultBitmap)
                                persistUpscaledImage(context.cacheDir, resultBitmap)?.let {
                                    onResultReady(it)
                                }
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    msgUpscaleFailed.format(e.message ?: "Unknown error"),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } finally {
                                onUpscalingChange(false)
                            }
                        }
                    }
                }
            }
        },
        onDownload = { upscaler ->
            downloadUi = UpscalerDownloadUiState(downloadingUpscalerId = upscaler.id)
            upscaler.startDownload(context)
        },
    )
}
