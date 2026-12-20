package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.paging.compose.LazyPagingItems
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.PromptFieldController

/**
 * Explicit-parameter host for the run screen's main surface: the top bar,
 * prompt/result/history pager and the crop/mask/draw editors layered above it.
 * [RunTailShellStateHolder] owns tab selection while the domain state remains
 * in the passed holders. This entry stays thin: it creates the shared scroll
 * behavior, pager-focus effect and interaction scope, installs the
 * predictive-back and interrupt-dialog wiring, then assembles the
 * `RunTailSections*` scaffold and editor hosts. The screens themselves live in
 * their own section files.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RunTailScreenHost(
    shell: RunTailShellStateHolder,
    pagerState: PagerState,
    modelId: String,
    model: Model?,
    backendHost: String,
    isRemote: Boolean,
    isCheckingBackend: Boolean,
    isRunning: Boolean,
    serviceInProgress: Boolean,
    backendReady: Boolean,
    errorMessage: String?,
    useImg2img: Boolean,
    supportsReferenceEditing: Boolean,
    remoteHasUpscalers: Boolean,
    ultrafixReadiness: UltrafixReadiness,
    presets: List<GenerationPresetEntity>,
    promptField: PromptFieldController,
    negativePromptField: PromptFieldController,
    tagAutocompleteAvailable: Boolean,
    mediaPickers: RunBodyMediaPickerActions,
    generationFlow: RunGenerationStateHolder,
    generationCoordinator: RunGenerationCoordinator,
    resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    resultSave: RunBodyResultSaveCoordinator,
    editFlow: RunCleanupAndroidEditFlow,
    parameterState: GenerationParameterStateHolder,
    screenDialogs: RunScreenDialogsStateHolder,
    historySession: HistorySessionStateHolder,
    historyManager: HistoryManager,
    historyFilter: HistoryFilter,
    pagedHistory: LazyPagingItems<HistoryItem>,
    historyTotalCount: Int,
    recentHistory: List<HistoryItem>,
    displayedFavorite: Boolean?,
    onExit: () -> Unit,
) {
    val uiScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val interactionSource = remember { MutableInteractionSource() }

    // The prompt fields live on page 0. When the user swipes to the result or
    // history page the suggestion popup is anchored absolutely and would linger,
    // so drop focus (which clears the suggestions) as soon as we leave page 0,
    // and keep the top-bar tab highlight in sync with the visible pager page.
    LaunchedEffect(pagerState.currentPage) {
        shell.onVisiblePageChanged(pagerState.currentPage)
        if (shouldClearPromptFocusOnPageChange(pagerState.currentPage)) {
            focusManager.clearFocus()
        }
    }

    // Only intercept back while a generation is running: back then offers to
    // interrupt the generation and stays on the screen (a second back exits).
    // In idle state the predictive back gesture can show NavHost's peek of
    // the previous destination.
    if (isRunning) {
        BackHandler { generationFlow.requestInterruptDialog() }
    }

    RunTailSectionsInterruptDialogHost(
        generationFlow = generationFlow,
        generationCoordinator = generationCoordinator,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                focusManager.clearFocus()
            },
    ) {
        RunTailSectionsScaffold(
            shell = shell,
            pagerState = pagerState,
            scrollBehavior = scrollBehavior,
            scope = uiScope,
            modelId = modelId,
            model = model,
            backendHost = backendHost,
            isRemote = isRemote,
            isCheckingBackend = isCheckingBackend,
            isRunning = isRunning,
            serviceInProgress = serviceInProgress,
            backendReady = backendReady,
            errorMessage = errorMessage,
            useImg2img = useImg2img,
            supportsReferenceEditing = supportsReferenceEditing,
            remoteHasUpscalers = remoteHasUpscalers,
            ultrafixReadiness = ultrafixReadiness,
            presets = presets,
            promptField = promptField,
            negativePromptField = negativePromptField,
            tagAutocompleteAvailable = tagAutocompleteAvailable,
            mediaPickers = mediaPickers,
            generationFlow = generationFlow,
            generationCoordinator = generationCoordinator,
            resultFlow = resultFlow,
            resultSave = resultSave,
            editFlow = editFlow,
            parameterState = parameterState,
            screenDialogs = screenDialogs,
            historySession = historySession,
            historyManager = historyManager,
            historyFilter = historyFilter,
            pagedHistory = pagedHistory,
            historyTotalCount = historyTotalCount,
            recentHistory = recentHistory,
            displayedFavorite = displayedFavorite,
            onExit = onExit,
        )
        RunTailSectionsEditorHosts(
            editFlow = editFlow,
            parameterState = parameterState,
            usesFixedCanvas = model?.usesFixedCanvas == true,
            scope = uiScope,
        )
    }
}
