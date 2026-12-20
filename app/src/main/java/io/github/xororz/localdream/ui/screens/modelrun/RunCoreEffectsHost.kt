package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.PatchScanner
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.ui.screens.PromptTokenCountEffect
import io.github.xororz.localdream.utils.LogCapture
import io.github.xororz.localdream.utils.ParamShareField
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Explicit-parameter host for the run screen's core session effects:
 * prompt/tag/share synchronization, local model/patch resolution startup,
 * initial parameter and recent-history restoration, one-shot gallery/UltraFix
 * handoff, clipboard probing, log capture and screen/view lifecycle. State
 * remains in the passed holders and [RunCoreSessionStateHolder]; rendering
 * stays in the screen and its tail/dialog hosts.
 */
@Composable
internal fun RunCoreEffectsHost(
    inputs: RunCoreInputs,
    modelId: String,
    model: Model?,
    isRemote: Boolean,
    initialAction: String,
    initialHistoryId: Long,
    hasInitialized: Boolean,
    backendHost: String,
    backendReady: Boolean,
    backendState: BackendService.BackendState,
    isCheckingBackend: Boolean,
    errorMessage: String?,
    generationPreferences: GenerationPreferences,
    modelRepository: ModelRepository,
    remoteRepository: RemoteRepository,
    historyManager: HistoryManager,
    screenDialogs: RunScreenDialogsStateHolder,
    generationFlow: RunGenerationStateHolder,
    resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    recentHistory: List<HistoryItem>,
    pagerState: PagerState,
    ultrafixReadiness: UltrafixReadiness,
    onApplyReproducedParams: (GenerationParameters, Set<ParamShareField>) -> Unit,
    onSendBitmapToImg2img: (Bitmap) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val session = remember { RunCoreSessionStateHolder() }

    // String resources hoisted to composable scope (lint: LocalContextGetResourceValueCall).
    val msgImportApplied = stringResource(R.string.import_applied)
    val msgImageLoadFailed = stringResource(R.string.image_load_failed)
    val msgHistoryItemUnavailable = stringResource(R.string.history_item_unavailable)
    val msgUltrafixPendingMissing = stringResource(R.string.ultrafix_pending_missing)
    val msgUltrafixTooSmall = stringResource(R.string.ultrafix_imported_too_small)

    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(modelId) {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val captureEnabled = prefs.getBoolean("enable_log_capture", false)
        if (captureEnabled) {
            LogCapture.start()
        }
        onDispose {
            if (captureEnabled) {
                LogCapture.stopAndPublish()
            }
            // Safety net for paths that bypass the top-bar exit (e.g. predictive back
            // popping the destination while not running).
            BackgroundGenerationService.clearCompleteState()
        }
    }

    LaunchedEffect(inputs.tagAutocompleteAvailable) {
        if (inputs.tagAutocompleteAvailable) {
            inputs.tagAutocompleteRepository.warmUp()
        }
    }

    LaunchedEffect(inputs.shareUseBase64, inputs.shareClearClipboardOnImport) {
        inputs.shareParams.syncPreferences(
            useBase64 = inputs.shareUseBase64,
            clearClipboardOnImport = inputs.shareClearClipboardOnImport,
        )
    }

    LaunchedEffect(inputs.promptField.isFocused, inputs.negativePromptField.isFocused) {
        inputs.promptBody.refreshEmbeddingNamesIfFocused(
            promptFocused = inputs.promptField.isFocused,
            negativePromptFocused = inputs.negativePromptField.isFocused,
        )
    }

    PromptTokenCountEffect(inputs.promptField, backendReady = backendReady, backendHost = backendHost)
    PromptTokenCountEffect(inputs.negativePromptField, backendReady = backendReady, backendHost = backendHost)

    LaunchedEffect(Unit) {
        inputs.parameters.applyLoadedUltrafixPreferences(
            steps = generationPreferences.observeUltrafixSteps(modelId).first(),
            denoiseSteps = generationPreferences.observeUltrafixDenoiseSteps(modelId).first(),
            qualityDenoise = generationPreferences.observeUltrafixQualityDenoise(modelId).first(),
        )
    }

    LaunchedEffect(Unit) {
        if (!isRemote) {
            modelRepository.ensureLoaded()
        }
    }

    LaunchedEffect(modelId, model?.runOnCpu) {
        if (
            shouldScanRunCoreResolutionCatalog(
                runOnCpu = model?.runOnCpu,
                usesFixedCanvas = model?.usesFixedCanvas == true,
                isDit = model?.isDit == true,
            )
        ) {
            // Remote models report the host's patch resolutions in the
            // catalog; local ones are scanned from the model directory.
            val patchResolutions = if (isRemote) {
                remoteRepository.resolutionsFor(modelId)
            } else {
                withContext(Dispatchers.IO) {
                    PatchScanner.scanAvailableResolutions(context, modelId)
                }
            }
            screenDialogs.onAvailableResolutionsLoaded(
                buildRunCoreResolutionCatalog(patchResolutions),
            )
        }
    }

    LaunchedEffect(modelId, model) {
        if (!hasInitialized && model != null) {
            val prefs = generationPreferences.getPreferences(modelId).first()
            val allowedRemoteSizes = resolveAllowedRunCoreRemoteSizes(
                isRemote = isRemote,
                usesFixedCanvas = model.usesFixedCanvas,
                runOnCpu = model.runOnCpu,
                isDit = model.isDit,
                hostResolutions = { remoteRepository.resolutionsFor(modelId) },
            )
            inputs.parameters.applyInitialParameters(
                prefs = prefs,
                defaults = model.defaults,
                usesFixedCanvas = model.usesFixedCanvas,
                runOnCpu = model.runOnCpu,
                isDit = model.isDit,
                useImg2img = inputs.useImg2img,
                allowedRemoteSizes = allowedRemoteSizes,
            )
            generationFlow.markInitialized()
        }
    }

    // Seed the result page with the most recent history image when nothing
    // has been generated this session yet; the empty state only remains for
    // models without any history. Re-checked after the decode so a result
    // that completed meanwhile is never overwritten.
    LaunchedEffect(recentHistory) {
        if (resultFlow.state.currentImage != null) return@LaunchedEffect
        val item = recentHistory.firstOrNull() ?: return@LaunchedEffect
        val bitmap = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(item.imageFile.absolutePath)
        }
        if (bitmap != null && resultFlow.state.currentImage == null) {
            resultFlow.onHistoryResultShown(
                bitmap = bitmap,
                params = item.params,
                modelId = item.modelId,
                historyId = item.id,
            )
        }
    }

    // One-shot handoff from the global gallery ("reproduce" / "send to
    // img2img") or standalone Upscale screen ("ultrafix"). Runs after saved
    // preferences/defaults are initialized so the model's aspect/size logic is
    // already settled, and validates that the history item still exists and
    // belongs to this model.
    LaunchedEffect(hasInitialized, initialAction, initialHistoryId) {
        val action = GalleryRunAction.fromWire(initialAction)
        if (!session.claimGalleryHandoff(action, initialHistoryId, hasInitialized)) {
            return@LaunchedEffect
        }
        // Handoff from the standalone Upscale screen: staged PNG -> result
        // slot -> UltraFix confirm dialog when the image fits the tiled window.
        // CFG 1.0 is applied automatically when it is the only blocker; other
        // blockers surface the same guidance dialog as the explicit entry.
        if (action == GalleryRunAction.ULTRAFIX) {
            if (!ultrafixReadiness.canRunInline && !ultrafixReadiness.canApplyRecommended) {
                resultFlow.openUltrafixGuidanceDialog()
                return@LaunchedEffect
            }
            if (ultrafixReadiness.canApplyRecommended) {
                inputs.parameters.onCfgChange(1f)
            }
            val stagedFile = File(context.filesDir, ULTRAFIX_PENDING_FILE)
            val bitmap = withContext(Dispatchers.IO) {
                val decoded = if (stagedFile.exists()) {
                    BitmapFactory.decodeFile(stagedFile.absolutePath)
                } else {
                    null
                }
                stagedFile.delete()
                decoded
            }
            if (bitmap == null) {
                Toast.makeText(context, msgUltrafixPendingMissing, Toast.LENGTH_SHORT).show()
                return@LaunchedEffect
            }
            val live = inputs.parameters.state
            resultFlow.applyUltrafixImport(
                bitmap = bitmap,
                bitmapWidth = bitmap.width,
                bitmapHeight = bitmap.height,
                cfg = live.cfg,
                modelId = modelId,
            )
            val tile = ultrafixTileSize(live.width, live.height)
            val fitsWindow = fitsUltrafixWindow(bitmap.width, bitmap.height, tile)
            if (fitsWindow) {
                resultFlow.openUltrafixConfirmDialog()
            } else {
                Toast.makeText(context, msgUltrafixTooSmall, Toast.LENGTH_SHORT).show()
            }
            scope.launch { pagerState.animateScrollToPage(1) }
            return@LaunchedEffect
        }
        val item = withContext(Dispatchers.IO) {
            historyManager.getItems(listOf(initialHistoryId)).firstOrNull()
        }
        if (item == null || item.modelId != modelId) {
            Toast.makeText(context, msgHistoryItemUnavailable, Toast.LENGTH_SHORT).show()
            return@LaunchedEffect
        }
        onApplyReproducedParams(item.params, ParamShareField.entries.toSet())
        when (action) {
            GalleryRunAction.REPRODUCE -> {
                Toast.makeText(context, msgImportApplied, Toast.LENGTH_SHORT).show()
                scope.launch { pagerState.animateScrollToPage(0) }
            }

            GalleryRunAction.EDIT -> {
                val source = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(item.imageFile.absolutePath)
                }
                if (source == null) {
                    Toast.makeText(context, msgImageLoadFailed, Toast.LENGTH_SHORT).show()
                } else {
                    onSendBitmapToImg2img(source)
                }
            }

            GalleryRunAction.ULTRAFIX -> Unit

            // handled above
            GalleryRunAction.NONE -> Unit
        }
    }

    // Detect shared params on the clipboard once the model is ready. Remote
    // mode has no local backend, so readiness is the health check finishing.
    LaunchedEffect(backendState, hasInitialized, isCheckingBackend) {
        inputs.shareParams.probeClipboardIfReady(
            hasInitialized = hasInitialized,
            isRemote = isRemote,
            isCheckingBackend = isCheckingBackend,
            hasError = errorMessage != null,
            localBackendRunning = backendState is BackendService.BackendState.Running,
        )
    }
}
