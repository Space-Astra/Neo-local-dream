package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.paging.compose.LazyPagingItems
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.PromptFieldController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Scaffold shell of the run screen: wires the collapsing [RunTailSectionsTopBar]
 * to the pager (tab clicks clear focus and animate to the resolved page, then
 * the visible page mirrors back into [shell]), shows the explicit offline
 * state when no model can be rendered, and otherwise hosts the three-page
 * [RunTailSectionsPager]. All state and actions are explicit parameters.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RunTailSectionsScaffold(
    shell: RunTailShellStateHolder,
    pagerState: PagerState,
    scrollBehavior: TopAppBarScrollBehavior,
    scope: CoroutineScope,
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
    val focusManager = LocalFocusManager.current
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            RunTailSectionsTopBar(
                shell = shell,
                modelName = model?.name,
                modelDescription = model?.description,
                scrollBehavior = scrollBehavior,
                isRunning = isRunning,
                onRequestInterrupt = {
                    generationFlow.requestInterruptDialog()
                },
                onExit = onExit,
                onSelectTab = { index ->
                    val targetPage = shell.requestTabSelection(index)
                    if (targetPage != null) {
                        scope.launch {
                            focusManager.clearFocus()
                            pagerState.animateScrollToPage(targetPage)
                        }
                    }
                },
            )
        },
    ) { paddingValues ->
        if (
            shouldShowRunTailOfflineState(
                hasModel = model != null,
                isRemote = isRemote,
                isCheckingBackend = isCheckingBackend,
            )
        ) {
            // Process recreation with the host unreachable (or the model
            // removed from it): the catalog re-fetch failed, so there is
            // no model to render. Show an explicit state instead of an
            // empty scaffold.
            RunTailSectionsOfflineState(paddingValues = paddingValues)
        }
        if (model != null) {
            RunTailSectionsPager(
                pagerState = pagerState,
                paddingValues = paddingValues,
                scope = scope,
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
            )
        }
    }
}
