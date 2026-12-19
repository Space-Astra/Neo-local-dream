package io.github.xororz.localdream.ui.screens.upscale

import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.xororz.localdream.BuildConfig
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.navigation.Screen
import io.github.xororz.localdream.navigation.popBackStackIfResumed
import io.github.xororz.localdream.remote.RemoteApiClient
import io.github.xororz.localdream.remote.RemoteProtocol
import io.github.xororz.localdream.ui.components.BlockingProgressOverlay
import io.github.xororz.localdream.ui.screens.modelrun.GalleryRunAction
import io.github.xororz.localdream.ui.theme.Motion
import io.github.xororz.localdream.utils.saveImage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Screen-level effects, image picker and UI for the upscale session. All
 * mutable state lives in [holder]; this composable only wires repository,
 * coroutine and navigation side effects into it.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun UpscaleSessionContent(
    navController: NavController,
    holder: UpscaleSessionStateHolder,
    modelId: String,
    isRemote: Boolean,
    remoteClient: RemoteApiClient?,
    upscalerRepository: UpscalerRepository,
    modelRepository: ModelRepository,
    remoteRepository: RemoteRepository,
    upscalerPreferences: SharedPreferences,
    initialImagePath: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backendHost = resolveUpscaleBackendHost(remoteClient?.generationHost)
    val availableUpscalers =
        if (isRemote) remoteRepository.remoteUpscalers() else upscalerRepository.upscalers

    LaunchedEffect(Unit) {
        if (!isRemote) upscalerRepository.ensureLoaded()
    }

    // String resources hoisted to composable scope (lint: LocalContextGetResourceValueCall).
    val msgImageResolutionTooLarge = stringResource(R.string.image_resolution_too_large)
    val msgFailedToLoadImage = stringResource(R.string.failed_to_load_image)
    val msgImageSaved = stringResource(R.string.image_saved)
    val msgUltrafixLocalOnly = stringResource(R.string.ultrafix_local_only)
    val msgUltrafixPickEmpty = stringResource(R.string.ultrafix_pick_model_empty)
    val msgUltrafixHandoffFailed = stringResource(R.string.ultrafix_handoff_failed)
    val enforceMaxPixels = BuildConfig.FLAVOR == "filter"

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        uri?.let { picked ->
            scope.launch {
                try {
                    val bitmap = decodeUpscaleImage(context, picked)
                    if (bitmap != null) {
                        val rejection = upscaleImageRejection(
                            width = bitmap.width,
                            height = bitmap.height,
                            enforceMaxPixels = enforceMaxPixels,
                        )
                        if (rejection == UpscaleImageRejection.TOO_LARGE) {
                            holder.showError(
                                msgImageResolutionTooLarge.format(bitmap.width, bitmap.height),
                            )
                        } else {
                            holder.applySelectedImage(picked, bitmap)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("UpscaleScreen", "Failed to load image", e)
                    holder.showError(msgFailedToLoadImage.format(e.message ?: ""))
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
            applyInitialUpscaleImage(
                holder = holder,
                initialImagePath = initialImagePath,
                enforceMaxPixels = enforceMaxPixels,
                tooLargeMessage = { width, height ->
                    msgImageResolutionTooLarge.format(width, height)
                },
                unreadableMessage = msgFailedToLoadImage.format(""),
            )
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
                val view = holder.viewTransform
                UpscaleImageCard(
                    imageUri = holder.selectedImageUri,
                    bitmap = holder.selectedBitmap,
                    scale = view.scale,
                    offsetX = view.offsetX,
                    offsetY = view.offsetY,
                    onPickImage = { imagePickerLauncher.launch("image/*") },
                    onClearImage = { holder.clearImage() },
                    onTransform = { newScale, newOffsetX, newOffsetY ->
                        holder.onTransform(newScale, newOffsetX, newOffsetY)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )

                val fabEnabled = holder.fabEnabled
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
                    onClick = { holder.requestRunDialog() },
                    containerColor = fabContainerColor,
                    contentColor = fabContentColor,
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = stringResource(R.string.upscale),
                    )
                }

                UpscaleResultPane(
                    originalUri = holder.selectedImageUri,
                    upscaledUri = holder.upscaledImageUri,
                    upscaledBitmap = holder.upscaledBitmap,
                    compareMode = holder.compareMode,
                    compareSplit = holder.compareSplit,
                    scale = view.scale,
                    offsetX = view.offsetX,
                    offsetY = view.offsetY,
                    isUpscaling = holder.isUpscaling,
                    onCompareModeChange = { holder.onCompareModeChange(it) },
                    onSplitChange = { holder.onSplitChange(it) },
                    onTransform = { newScale, newOffsetX, newOffsetY ->
                        holder.onTransform(newScale, newOffsetX, newOffsetY)
                    },
                    onResetView = { holder.resetView() },
                    onSave = {
                        val bitmap = holder.upscaledBitmap
                        if (bitmap != null) {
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
                                        holder.showError(error)
                                    },
                                )
                            }
                        }
                    },
                    onSendToUltrafix = {
                        val decision = holder.requestUltrafixHandoff(isRemote = isRemote) {
                            downloadedSdxlModels(modelRepository.models).isNotEmpty()
                        }
                        when (decision) {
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

                            UltrafixHandoffDecision.OPEN_PICKER -> Unit
                        }
                    },
                )
            }

            // Floating Error Message
            UpscaleErrorBanner(
                message = holder.errorMessage,
                onDismiss = { holder.dismissError() },
            )
        }

        BlockingProgressOverlay(visible = holder.isUpscaling) {
            ContainedLoadingIndicator()
            Text(
                text = stringResource(R.string.upscaling_image),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    if (holder.showUltrafixModelPicker) {
        val candidates = downloadedSdxlModels(modelRepository.models)
        UltrafixModelPickerDialog(
            candidates = candidates,
            onDismiss = { holder.dismissUltrafixModelPicker() },
            onSelect = { target ->
                val resultBitmap = holder.consumeUltrafixResult()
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

    if (holder.showUpscalerDialog) {
        UpscaleRunDialog(
            upscalers = availableUpscalers,
            upscalerRepository = upscalerRepository,
            modelId = modelId,
            upscalerPreferences = upscalerPreferences,
            selectedBitmap = holder.selectedBitmap,
            isRemote = isRemote,
            remoteRepository = remoteRepository,
            backendHost = backendHost,
            scope = scope,
            onDismiss = { holder.dismissRunDialog() },
            onUpscalingChange = { holder.onUpscalingChange(it) },
            onUpscaled = { bitmap -> holder.onUpscaled(bitmap) },
            onResultReady = { uri -> holder.onResultReady(uri) },
        )
    }
}
