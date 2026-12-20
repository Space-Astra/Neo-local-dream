package io.github.xororz.localdream.ui.screens.remote

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.xororz.localdream.R
import java.util.concurrent.Executors

/**
 * Full-screen controller-side QR scanner. Requests CAMERA at open time, binds
 * a back-camera Preview + ImageAnalysis with CameraX, and invokes [onScanned]
 * once with the canonical `host:port` when a Local Dream host QR is decoded.
 */
@Composable
internal fun RemoteQrScannerDialog(
    onScanned: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted }
    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    var invalidCode by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    var handled by remember { mutableStateOf(false) }
    val currentOnScanned by rememberUpdatedState(onScanned)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            if (hasPermission && !cameraFailed) {
                QrCameraPreview(
                    onFrameText = { text ->
                        if (!handled) {
                            val payload = parseRemoteQrPayload(text)
                            if (payload != null) {
                                handled = true
                                currentOnScanned(payload)
                            } else {
                                invalidCode = true
                            }
                        }
                    },
                    onCameraError = { cameraFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.remote_qr_scan_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.remote_qr_scan_cancel),
                            color = Color.White,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .border(
                            width = 2.dp,
                            color = Color.White.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(16.dp),
                        ),
                )
                Spacer(Modifier.weight(1f))
                val message = when {
                    !hasPermission -> stringResource(R.string.remote_qr_scan_permission)
                    cameraFailed -> stringResource(R.string.remote_qr_scan_camera_failed)
                    invalidCode -> stringResource(R.string.remote_qr_scan_invalid)
                    else -> stringResource(R.string.remote_qr_scan_hint)
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasPermission && (invalidCode || cameraFailed)) {
                        Color(0xFFFFB4AB)
                    } else {
                        Color.White
                    },
                    textAlign = TextAlign.Center,
                )
                if (!hasPermission) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    ) {
                        Text(stringResource(R.string.remote_qr_scan_grant))
                    }
                }
            }
        }
    }
}

/**
 * CameraX preview + QR frame analysis. The analyzer posts decoded text back on
 * the main executor and only the latest frame is kept, so a slow decode cannot
 * build up a backlog.
 */
@Composable
private fun QrCameraPreview(
    onFrameText: (String) -> Unit,
    onCameraError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnFrameText by rememberUpdatedState(onFrameText)
    val currentOnCameraError by rememberUpdatedState(onCameraError)
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val decoder = remember { RemoteQrScanDecoder() }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    DisposableEffect(lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null
        var boundAnalysis: ImageAnalysis? = null
        val bindListener = Runnable {
            runCatching {
                val provider = providerFuture.get()
                val preview = CameraPreview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1280, 960),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(resolutionSelector)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { image ->
                    try {
                        val text = decoder.decode(image)
                        if (text != null) {
                            mainExecutor.execute { currentOnFrameText(text) }
                        }
                    } finally {
                        image.close()
                    }
                }
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
                boundProvider = provider
                boundAnalysis = analysis
            }.onFailure {
                mainExecutor.execute { currentOnCameraError() }
            }
        }
        providerFuture.addListener(bindListener, mainExecutor)
        onDispose {
            boundAnalysis?.clearAnalyzer()
            boundProvider?.unbindAll()
            analysisExecutor.shutdown()
        }
    }
    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}
