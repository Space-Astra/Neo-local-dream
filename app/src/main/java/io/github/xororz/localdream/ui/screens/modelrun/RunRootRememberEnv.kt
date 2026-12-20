package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService

/**
 * Remembers the run screen's environment: services' observed state, Android
 * repositories/preferences, the resolved model and its capability traits, plus
 * the shell pager/tab holders and string resources. Remember keys match the
 * original inline declarations so every object keeps its previous lifetime.
 */
@Composable
internal fun rememberRunRootEnvironment(
    modelId: String,
    isRemote: Boolean,
): RunRootEnvironment {
    val serviceState by BackgroundGenerationService.generationState.collectAsState()
    val backendState by BackendService.backendState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val generationPreferences = remember { GenerationPreferences(context) }
    val coroutineScope = rememberCoroutineScope()
    val modelRepository = remember { ModelRepository.getInstance(context) }
    val remoteRepository = remember { RemoteRepository.getInstance(context) }
    // Control client for the host device; null in local mode. The generation
    // host feeds every backend HTTP call (generate/tokenize/health).
    val remoteClient = remember(remoteRepository.connection) {
        if (isRemote) remoteRepository.client() else null
    }
    val backendHost = resolveRunRootBackendHost(
        remoteGenerationHost = remoteClient?.generationHost,
        localHost = BackgroundGenerationService.LOCAL_BACKEND_HOST,
    )

    // String resources hoisted to composable scope (lint: LocalContextGetResourceValueCall).
    val messages = rememberRunRootMessages()
    // Reaches the screen with the repository already loaded on the normal
    // navigation path; resolves asynchronously after process recreation.
    val model = if (isRemote) {
        remember(remoteRepository.models) {
            resolveRunRootModel(
                modelId = modelId,
                isRemote = true,
                localModels = emptyList(),
                remoteModels = remoteRepository.models,
            )
        }
    } else {
        remember(modelRepository.models) {
            resolveRunRootModel(
                modelId = modelId,
                isRemote = false,
                localModels = modelRepository.models,
                remoteModels = emptyList(),
            )
        }
    }
    val traits = runRootModelTraitsOf(model)
    val historyManager = remember { HistoryManager(context) }
    val presetRepository = remember { PresetRepository(context) }
    val presets by remember { presetRepository.observePresets() }
        .collectAsState(initial = emptyList())
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val shellState = remember { RunTailShellStateHolder() }
    val knownModelIds by remember { historyManager.observeKnownModelIds() }
        .collectAsState(initial = emptyList())
    val knownSchedulers by remember { historyManager.observeKnownSchedulers() }
        .collectAsState(initial = emptyList())
    val knownSizes by remember { historyManager.observeKnownSizes() }
        .collectAsState(initial = emptyList())
    val upscalerRepository = remember { UpscalerRepository.getInstance(context) }
    val upscalerPreferences =
        remember { context.getSharedPreferences("upscaler_prefs", Context.MODE_PRIVATE) }

    return RunRootEnvironment(
        context = context,
        scope = scope,
        coroutineScope = coroutineScope,
        modelId = modelId,
        isRemote = isRemote,
        model = model,
        traits = traits,
        remoteClient = remoteClient,
        backendHost = backendHost,
        generationPreferences = generationPreferences,
        modelRepository = modelRepository,
        remoteRepository = remoteRepository,
        historyManager = historyManager,
        presets = presets,
        upscalerRepository = upscalerRepository,
        upscalerPreferences = upscalerPreferences,
        pagerState = pagerState,
        shellState = shellState,
        knownModelIds = knownModelIds,
        knownSchedulers = knownSchedulers,
        knownSizes = knownSizes,
        remoteHasUpscalers = remoteRepository.upscalerPaths.isNotEmpty(),
        serviceState = serviceState,
        backendState = backendState,
        messages = messages,
    )
}

/** Hoists every run-screen string resource once in a single stable bundle. */
@Composable
private fun rememberRunRootMessages(): RunRootMessages = RunRootMessages(
    mediaPermissionHint = stringResource(R.string.media_permission_hint),
    backendFailed = stringResource(R.string.backend_failed),
    importNoParams = stringResource(R.string.import_no_params),
    upscaleFailed = stringResource(R.string.upscale_failed),
    ultrafixFailed = stringResource(R.string.ultrafix_failed),
    unknownError = stringResource(R.string.unknown_error),
    saveFailed = stringResource(R.string.save_failed_detail),
    img2imgFailed = stringResource(R.string.img2img_failed_detail),
    reportSuccess = stringResource(R.string.report_success),
    reportFailed = stringResource(R.string.report_failed),
    noImageAvailable = stringResource(R.string.no_image_available),
    remoteSelectFailed = stringResource(R.string.remote_select_failed),
)
