package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.xororz.localdream.BuildConfig
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.navigation.Screen
import io.github.xororz.localdream.navigation.popBackStackIfResumed
import io.github.xororz.localdream.remote.RemoteProtocol
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.ui.components.BlockingProgressOverlay
import io.github.xororz.localdream.ui.screens.modelrun.GalleryRunAction
import io.github.xororz.localdream.ui.screens.upscale.UltrafixHandoffDecision
import io.github.xororz.localdream.ui.screens.upscale.UltrafixModelPickerDialog
import io.github.xororz.localdream.ui.screens.upscale.UpscaleErrorBanner
import io.github.xororz.localdream.ui.screens.upscale.UpscaleImageCard
import io.github.xororz.localdream.ui.screens.upscale.UpscaleResultPane
import io.github.xororz.localdream.ui.screens.upscale.UpscaleRunDialog
import io.github.xororz.localdream.ui.screens.upscale.UpscaleViewTransform
import io.github.xororz.localdream.ui.screens.upscale.applyUpscaleGesture
import io.github.xororz.localdream.ui.screens.upscale.cleanupUpscaledTempFiles
import io.github.xororz.localdream.ui.screens.upscale.exceedsUpscaleInputBudget
import io.github.xororz.localdream.ui.screens.upscale.requestUpscalerStart
import io.github.xororz.localdream.ui.screens.upscale.requestUpscalerStop
import io.github.xororz.localdream.ui.screens.upscale.stageUltrafixResult
import io.github.xororz.localdream.ui.screens.upscale.ultrafixHandoffDecision
import io.github.xororz.localdream.ui.theme.Motion
import io.github.xororz.localdream.utils.saveImage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun UpscaleScreen(
    navController: NavController,
    initialImagePath: String? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelId = "upscaler_standalone"

    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var upscaledImageUri by remember { mutableStateOf<Uri?>(null) }
    var upscaledBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isUpscaling by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    // Curtain comparison of original vs upscaled result (when a result exists).
    var compareMode by remember { mutableStateOf(true) }
    var compareSplit by remember { mutableFloatStateOf(0.5f) }

    var sharedScale by remember { mutableFloatStateOf(1f) }
    var sharedOffsetX by remember { mutableFloatStateOf(0f) }
    var sharedOffsetY by remember { mutableFloatStateOf(0f) }

    var showUpscalerDialog by remember { mutableStateOf(false) }
    // Model picker for handing the upscaled result to UltraFix on an SDXL model.
    var showUltrafixModelPicker by remember { mutableStateOf(false) }
    val upscalerRepository = remember { UpscalerRepository.getInstance(context) }
    val modelRepository = remember { ModelRepository.getInstance(context) }
    val remoteRepository = remember { RemoteRepository.getInstance(context) }
    // Connected-device mode snapshot at entry: the host runs its native
    // backend in upscaler mode and does the actual work; this device never
    // spawns a local process. restore() first so a process-recreated entry
    // doesn't misread a saved connection as local mode.
    val isRemote = remember {
        remoteRepository.restore()
        remoteRepository.isActive
    }
    val remoteClient = remember { if (isRemote) remoteRepository.client() else null }
    val backendHost = remoteClient?.generationHost
        ?: BackgroundGenerationService.LOCAL_BACKEND_HOST
    val availableUpscalers =
        if (isRemote) remoteRepository.remoteUpscalers() else upscalerRepository.upscalers
    LaunchedEffect(Unit) {
        if (!isRemote) upscalerRepository.ensureLoaded()
    }
    val upscalerPreferences =
        remember { context.getSharedPreferences("upscaler_prefs", Context.MODE_PRIVATE) }

    // String resources hoisted to composable scope (lint: LocalContextGetResourceValueCall).
    val msgImageResolutionTooLarge = stringResource(R.string.image_resolution_too_large)
    val msgFailedToLoadImage = stringResource(R.string.failed_to_load_image)
    val msgImageSaved = stringResource(R.string.image_saved)
    val msgUltrafixLocalOnly = stringResource(R.string.ultrafix_local_only)
    val msgUltrafixPickEmpty = stringResource(R.string.ultrafix_pick_model_empty)
    val msgUltrafixHandoffFailed = stringResource(R.string.ultrafix_handoff_failed)

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        uri?.let {
            scope.launch(Dispatchers.IO) {
                try {
                    val bitmap = context.contentResolver.openInputStream(it)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }

                    if (bitmap != null) {
                        if (
                            exceedsUpscaleInputBudget(
                                width = bitmap.width,
                                height = bitmap.height,
                                enforceMaxPixels = BuildConfig.FLAVOR == "filter",
                            )
                        ) {
                            withContext(Dispatchers.Main) {
                                errorMessage = msgImageResolutionTooLarge.format(
                                    bitmap.width,
                                    bitmap.height,
                                )
                            }
                        } else {
                            selectedImageUri = it
                            selectedBitmap = bitmap
                            withContext(Dispatchers.Main) {
                                sharedScale = 1f
                                sharedOffsetX = 0f
                                sharedOffsetY = 0f
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("UpscaleScreen", "Failed to load image", e)
                    withContext(Dispatchers.Main) {
                        errorMessage = msgFailedToLoadImage.format(e.message ?: "")
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        modelRepository.ensureLoaded()
        launch(Dispatchers.IO) {
            cleanupUpscaledTempFiles(context.cacheDir)
        }
        // Preloaded from the global gallery: open with that history image
        // already selected, applying the same pixel-budget check as the picker.
        if (!initialImagePath.isNullOrBlank()) {
            val file = File(initialImagePath)
            val bitmap = withContext(Dispatchers.IO) {
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            }
            if (bitmap == null) {
                errorMessage = msgFailedToLoadImage.format("")
            } else if (
                exceedsUpscaleInputBudget(
                    width = bitmap.width,
                    height = bitmap.height,
                    enforceMaxPixels = BuildConfig.FLAVOR == "filter",
                )
            ) {
                errorMessage = msgImageResolutionTooLarge.format(bitmap.width, bitmap.height)
            } else {
                selectedImageUri = Uri.fromFile(file)
                selectedBitmap = bitmap
            }
        }
        if (isRemote) {
            // Process recreation lands here before the list screen's catalog
            // refresh; without it the upscaler list (and paths) stay empty.
            if (remoteRepository.upscalerPaths.isEmpty()) {
                remoteRepository.refresh()
            }
            remoteClient?.let { client ->
                client.selectModel(RemoteProtocol.UPSCALER_MODEL_ID, 512, 512)
                // Wait until the host's upscaler process answers /health so an
                // immediate upscale doesn't hit a connection refused. Bounded;
                // on timeout the upscale itself will surface the error.
                repeat(30) {
                    if (client.checkGenerationHealth()) return@let
                    delay(1000)
                }
            }
        } else {
            requestUpscalerStart(context, modelId)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRemote) {
                remoteRepository.stopHostBackendAsync(RemoteProtocol.UPSCALER_MODEL_ID)
            } else {
                requestUpscalerStop(context)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.image_upscale)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStackIfResumed() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UpscaleImageCard(
                    imageUri = selectedImageUri,
                    bitmap = selectedBitmap,
                    scale = sharedScale,
                    offsetX = sharedOffsetX,
                    offsetY = sharedOffsetY,
                    onPickImage = { imagePickerLauncher.launch("image/*") },
                    onClearImage = {
                        selectedImageUri = null
                        selectedBitmap = null
                        sharedScale = 1f
                        sharedOffsetX = 0f
                        sharedOffsetY = 0f
                    },
                    onTransform = { newScale, newOffsetX, newOffsetY ->
                        sharedScale = newScale
                        sharedOffsetX = newOffsetX
                        sharedOffsetY = newOffsetY
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )

                val fabEnabled = selectedBitmap != null && !isUpscaling
                val fabContainerColor by animateColorAsState(
                    targetValue = if (fabEnabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    animationSpec = tween(Motion.DurationMedium),
                    label = "FabContainerColor",
                )
                val fabContentColor by animateColorAsState(
                    targetValue = if (fabEnabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    },
                    animationSpec = tween(Motion.DurationMedium),
                    label = "FabContentColor",
                )
                FloatingActionButton(
                    onClick = {
                        if (fabEnabled) {
                            showUpscalerDialog = true
                        }
                    },
                    containerColor = fabContainerColor,
                    contentColor = fabContentColor,
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = stringResource(R.string.upscale),
                    )
                }

                UpscaleResultPane(
                    originalUri = selectedImageUri,
                    upscaledUri = upscaledImageUri,
                    upscaledBitmap = upscaledBitmap,
                    compareMode = compareMode,
                    compareSplit = compareSplit,
                    scale = sharedScale,
                    offsetX = sharedOffsetX,
                    offsetY = sharedOffsetY,
                    isUpscaling = isUpscaling,
                    onCompareModeChange = { compareMode = it },
                    onSplitChange = { compareSplit = it },
                    onTransform = { newScale, newOffsetX, newOffsetY ->
                        sharedScale = newScale
                        sharedOffsetX = newOffsetX
                        sharedOffsetY = newOffsetY
                    },
                    onResetView = {
                        sharedScale = 1f
                        sharedOffsetX = 0f
                        sharedOffsetY = 0f
                    },
                    onSave = {
                        upscaledBitmap?.let { bitmap ->
                            scope.launch {
                                saveImage(
                                    context = context,
                                    bitmap = bitmap,
                                    onSuccess = {
                                        Toast.makeText(
                                            context,
                                            msgImageSaved,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    onError = { error ->
                                        errorMessage = error
                                    },
                                )
                            }
                        }
                    },
                    onSendToUltrafix = {
                        when (
                            ultrafixHandoffDecision(
                                isRemote = isRemote,
                                hasDownloadedSdxl = {
                                    modelRepository.models.any { it.isDownloaded && it.isSdxl }
                                },
                            )
                        ) {
                            UltrafixHandoffDecision.SHOW_LOCAL_ONLY -> Toast.makeText(
                                context,
                                msgUltrafixLocalOnly,
                                Toast.LENGTH_SHORT,
                            ).show()

                            UltrafixHandoffDecision.SHOW_EMPTY -> Toast.makeText(
                                context,
                                msgUltrafixPickEmpty,
                                Toast.LENGTH_SHORT,
                            ).show()

                            UltrafixHandoffDecision.OPEN_PICKER -> showUltrafixModelPicker = true
                        }
                    },
                )
            }

            // Floating Error Message
            UpscaleErrorBanner(
                message = errorMessage,
                onDismiss = { errorMessage = null },
            )
        }

        BlockingProgressOverlay(visible = isUpscaling) {
            ContainedLoadingIndicator()
            Text(
                text = stringResource(R.string.upscaling_image),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    if (showUltrafixModelPicker) {
        val candidates = modelRepository.models.filter { it.isDownloaded && it.isSdxl }
        UltrafixModelPickerDialog(
            candidates = candidates,
            onDismiss = { showUltrafixModelPicker = false },
            onSelect = { target ->
                val resultBitmap = upscaledBitmap
                showUltrafixModelPicker = false
                if (resultBitmap != null) {
                    // Stage the upscaled result in filesDir (the cache temp is
                    // cleaned on the next UpscaleScreen entry) and hand the
                    // target run screen an UltraFix action.
                    scope.launch {
                        val saved = stageUltrafixResult(context.filesDir, resultBitmap)
                        if (!saved) {
                            Toast.makeText(
                                context,
                                msgUltrafixHandoffFailed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else {
                            navController.navigate(
                                Screen.ModelRun.createRoute(
                                    modelId = target.id,
                                    action = GalleryRunAction.ULTRAFIX.wire,
                                ),
                            )
                        }
                    }
                }
            },
        )
    }

    if (showUpscalerDialog) {
        UpscaleRunDialog(
            upscalers = availableUpscalers,
            upscalerRepository = upscalerRepository,
            modelId = modelId,
            upscalerPreferences = upscalerPreferences,
            selectedBitmap = selectedBitmap,
            isRemote = isRemote,
            remoteRepository = remoteRepository,
            backendHost = backendHost,
            scope = scope,
            onDismiss = { showUpscalerDialog = false },
            onUpscalingChange = { isUpscaling = it },
            onUpscaled = { bitmap ->
                upscaledBitmap = bitmap
                compareSplit = 0.5f
            },
            onResultReady = { uri ->
                upscaledImageUri = uri
            },
        )
    }
}

// Longest-side cap for previewing high-res images. 4096 is the universal max GPU texture
// size, and 4096^2 * 4 = 67MB stays under the hardware Canvas ~100MB per-bitmap limit.
private const val MAX_DISPLAY_DIMENSION = 4096

@Composable
fun ZoomableImage(
    imageUri: Uri?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    onTransform: (scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    useOriginalSize: Boolean = false,
) {
    val context = LocalContext.current

    var currentScale by remember { mutableFloatStateOf(1f) }
    var currentOffsetX by remember { mutableFloatStateOf(0f) }
    var currentOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(scale, offsetX, offsetY) {
        currentScale = scale
        currentOffsetX = offsetX
        currentOffsetY = offsetY
    }

    val imageRequest = remember(imageUri, useOriginalSize) {
        ImageRequest.Builder(context)
            .data(imageUri)
            .apply {
                if (useOriginalSize) {
                    // Cap the decoded preview to MAX_DISPLAY_DIMENSION on the long side.
                    // A hardware Canvas refuses to draw bitmaps over ~100MB
                    // (RecordingCanvas: "trying to draw too large bitmap"), and an upscaled
                    // result can easily exceed that (e.g. 5760x5760 = 132MB). The cap keeps
                    // the preview under the Canvas/GPU-texture limit while staying sharp under
                    // zoom; saving still uses the full-resolution bitmap.
                    size(MAX_DISPLAY_DIMENSION, MAX_DISPLAY_DIMENSION)
                    memoryCacheKey(imageUri.toString() + "_display")
                }
            }
            .build()
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val next = applyUpscaleGesture(
                        current = UpscaleViewTransform(
                            scale = currentScale,
                            offsetX = currentOffsetX,
                            offsetY = currentOffsetY,
                        ),
                        panX = pan.x,
                        panY = pan.y,
                        zoom = zoom,
                    )
                    currentScale = next.scale
                    currentOffsetX = next.offsetX
                    currentOffsetY = next.offsetY
                    onTransform(next.scale, next.offsetX, next.offsetY)
                }
            },
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = currentScale
                    scaleY = currentScale
                    translationX = currentOffsetX
                    translationY = currentOffsetY
                },
            contentScale = ContentScale.Fit,
        )
    }
}
