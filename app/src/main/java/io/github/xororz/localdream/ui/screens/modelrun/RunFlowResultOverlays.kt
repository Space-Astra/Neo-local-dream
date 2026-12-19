package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.components.GenerationParamsDialog
import io.github.xororz.localdream.ui.components.OverlayIconButton
import io.github.xororz.localdream.ui.components.ZoomableImageOverlay
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.ui.screens.ModelRunConfirmDialog
import io.github.xororz.localdream.utils.reportImage
import kotlinx.coroutines.launch

/**
 * Result-page report confirmation, parameters dialog and full-screen preview.
 * Every piece of state and every callback is passed in explicitly; the host
 * only owns the transient report-submission coroutine.
 */
@Composable
internal fun RunFlowResultOverlays(
    reportVisible: Boolean,
    parametersVisible: Boolean,
    previewVisible: Boolean,
    bitmap: Bitmap?,
    params: GenerationParameters?,
    paramsModelId: String,
    modelName: String,
    useImg2img: Boolean,
    reportSuccessMessage: String,
    reportFailedMessage: String,
    onDismissReport: () -> Unit,
    onShareParams: () -> Unit,
    onSendToImg2img: () -> Unit,
    onReproduce: () -> Unit,
    onDismissParameters: () -> Unit,
    onDismissPreview: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (reportVisible && bitmap != null && params != null) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.report),
            text = stringResource(R.string.report_image_confirm),
            confirmText = stringResource(R.string.report),
            dismissText = stringResource(R.string.cancel),
            destructiveConfirm = true,
            onConfirm = {
                onDismissReport()
                scope.launch {
                    reportImage(
                        bitmap = bitmap,
                        modelName = modelName,
                        params = params,
                        onSuccess = {
                            Toast.makeText(
                                context,
                                reportSuccessMessage,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onError = {
                            Toast.makeText(
                                context,
                                reportFailedMessage,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                }
            },
            onDismiss = onDismissReport,
        )
    }

    if (parametersVisible && params != null) {
        GenerationParamsDialog(
            title = stringResource(R.string.params_detail),
            params = params,
            modelId = paramsModelId,
            showImg2imgButton = useImg2img,
            onShare = onShareParams,
            onSendToImg2img = onSendToImg2img,
            onReproduce = onReproduce,
            onDismiss = onDismissParameters,
        )
    }

    if (previewVisible && bitmap != null) {
        ZoomableImageOverlay(
            bitmap = bitmap,
            onDismiss = onDismissPreview,
            showScaleIndicator = true,
            topEndContent = {
                OverlayIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "close preview",
                    onClick = onDismissPreview,
                )
            },
        )
    }
}
