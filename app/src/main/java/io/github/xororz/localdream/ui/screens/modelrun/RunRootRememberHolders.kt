package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.xororz.localdream.ui.screens.PathData

/**
 * Remembers the run screen's domain holders and coordinators: core inputs
 * (prompt/preset/parameters/share), history-detail session, result flow and
 * save coordinator, generation state/coordinator, dialog/edit flows, media
 * pickers and UltraFix readiness. The holders stay authoritative for their
 * domains; this factory only wires them exactly as the screen did inline.
 */
@Composable
internal fun rememberRunRootHolders(env: RunRootEnvironment): RunRootHolders {
    val context = env.context
    val scope = env.scope
    val modelId = env.modelId
    val model = env.model
    val traits = env.traits

    // Core inputs (tag/prompt controllers, parameters, share/import and their
    // cross-domain actions) live in the core coordinator; the aliases below
    // keep the existing host wiring and parameter read sites thin.
    val core = rememberRunCoreInputs(
        modelId = modelId,
        scope = scope,
        generationPreferences = env.generationPreferences,
        isRemote = env.isRemote,
        remoteUseImg2img = env.remoteRepository.useImg2img,
        usesFixedCanvas = traits.usesFixedCanvas,
        runOnCpu = traits.runOnCpu,
        isDit = traits.isDit,
    )
    val promptField = core.promptField
    val negativePromptField = core.negativePromptField
    val parameterState = core.parameters
    val shareParamsHolder = core.shareParams
    val useImg2img = core.useImg2img

    val cfg by parameterState.cfgState
    val currentWidth by parameterState.widthState
    val currentHeight by parameterState.heightState

    val historySession = rememberRunRootHistorySession(env)
    val historyState = historySession.state

    // Result/output state and result-action dialogs live in the holder; the
    // snapshot below is read-only Compose state for the screen body.
    val resultFlow = remember(modelId) {
        RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>(modelId)
    }
    val resultState = resultFlow.state
    val resultSave = remember(resultFlow) {
        RunBodyResultSaveCoordinator(
            context = context,
            scope = env.coroutineScope,
            resultFlow = resultFlow,
        )
    }

    // Generation execution state (progress, backend readiness, batch position,
    // returned seed, recorded template) lives in its holder.
    val generationFlow = remember(modelId) {
        RunGenerationStateHolder(
            initialTemplate = initialGenerationTemplate(
                usesFixedCanvas = model?.usesFixedCanvas == true,
                runOnCpu = model?.runOnCpu == true,
                isDit = model?.isDit == true,
            ),
        )
    }
    val generationState = generationFlow.state

    // Dialog/panel visibility and history-filter state live in the holder.
    val screenDialogs = remember(modelId) { RunScreenDialogsStateHolder(modelId) }
    val dialogsState = screenDialogs.state

    // Prompt image-edit slice: crop, inpaint mask, drawing overlay, native-edit
    // references and their editor flags live in the holder; `editState` is the
    // read-only Compose snapshot and every write goes through editFlow.
    val editFlow = remember(modelId) {
        RunCleanupImageEditStateHolder<Bitmap, Uri, AndroidRect, EditReferenceSelection, PathData>(
            referenceUri = { it.uri },
        )
    }
    val editState = editFlow.state

    // Generation execution coordinator: owns service intents, health polling,
    // batch/UltraFix jobs and teardown; the holder owns the observable state.
    val generationCoordinator = remember(modelId) {
        RunGenerationCoordinator(
            context = context,
            scope = scope,
            isRemote = env.isRemote,
            modelId = modelId,
            generation = generationFlow,
            resultFlow = resultFlow,
            editFlow = editFlow,
            parameters = parameterState,
            promptField = promptField,
            negativePromptField = negativePromptField,
            historyManager = env.historyManager,
            pagerState = env.pagerState,
            remoteRepository = env.remoteRepository,
        )
    }

    val ultrafixReadiness = remember(model?.isSdxl, useImg2img, cfg) {
        evaluateUltrafixReadiness(
            isSdxl = model?.isSdxl == true,
            useImg2img = useImg2img,
            cfg = cfg,
        )
    }

    // A DiT base image is cropped to the exact output size, so any size change
    // (sliders, imported params, restored preferences) invalidates it and its
    // mask; the user has to crop again. References have no size tie and stay.
    LaunchedEffect(currentWidth, currentHeight) {
        val base = editState.croppedBitmap
        editFlow.clearBaseImageIfCanvasChanged(
            isDit = model?.isDit == true,
            baseWidth = base?.width,
            baseHeight = base?.height,
            canvasWidth = currentWidth,
            canvasHeight = currentHeight,
        )
    }

    // Base-image picker routes through the crop editor; edit references append
    // to the current reference set (no count limit: each reference lengthens
    // the DiT sequence, and how many fit is left to the user).
    val mediaPickers = rememberRunBodyMediaPickers(
        onBaseImagePicked = editFlow::beginCrop,
        onEditReferencesPicked = { uris ->
            addRunCleanupEditReferences(
                context = context,
                scope = scope,
                editFlow = editFlow,
                uris = uris,
                saveFailedMessage = env.messages.saveFailed,
                unknownErrorMessage = env.messages.unknownError,
            )
        },
        mediaPermissionHint = env.messages.mediaPermissionHint,
    )

    return RunRootHolders(
        historySession = historySession,
        historyState = historyState,
        resultFlow = resultFlow,
        resultState = resultState,
        resultSave = resultSave,
        generationFlow = generationFlow,
        generationState = generationState,
        generationCoordinator = generationCoordinator,
        screenDialogs = screenDialogs,
        dialogsState = dialogsState,
        editFlow = editFlow,
        core = core,
        promptField = promptField,
        negativePromptField = negativePromptField,
        parameterState = parameterState,
        shareParamsHolder = shareParamsHolder,
        mediaPickers = mediaPickers,
        ultrafixReadiness = ultrafixReadiness,
    )
}
