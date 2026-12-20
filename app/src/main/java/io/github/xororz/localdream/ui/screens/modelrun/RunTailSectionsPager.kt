package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.paging.compose.LazyPagingItems
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.PromptFieldController
import kotlinx.coroutines.CoroutineScope

/**
 * Horizontal pager for the run screen's three pages: prompt (0), result (1)
 * and history (2). Applies the scaffold content padding and consumes those
 * insets so the prompt page's imePadding only reserves the remaining IME
 * height, instead of double-counting the navigation bar. Each page is a
 * separately parameterised section composable.
 */
@Composable
internal fun RunTailSectionsPager(
    pagerState: PagerState,
    paddingValues: PaddingValues,
    scope: CoroutineScope,
    modelId: String,
    model: Model,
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
) {
    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            // Mark the Scaffold insets (incl. the navigation bar) as
            // consumed so the prompt page's imePadding only reserves the
            // remaining IME height, instead of double-counting the nav
            // bar and leaving a background strip above the keyboard.
            .consumeWindowInsets(paddingValues),
    ) { page ->
        when (page) {
            0 -> RunTailSectionsPromptPage(
                backendHost = backendHost,
                isCheckingBackend = isCheckingBackend,
                isRunning = isRunning,
                serviceInProgress = serviceInProgress,
                backendReady = backendReady,
                errorMessage = errorMessage,
                useImg2img = useImg2img,
                supportsReferenceEditing = supportsReferenceEditing,
                usesFixedCanvas = model.usesFixedCanvas,
                runOnCpu = model.runOnCpu,
                tagAutocompleteAvailable = tagAutocompleteAvailable,
                presets = presets,
                promptField = promptField,
                negativePromptField = negativePromptField,
                mediaPickers = mediaPickers,
                generationFlow = generationFlow,
                generationCoordinator = generationCoordinator,
                resultFlow = resultFlow,
                editFlow = editFlow,
                parameterState = parameterState,
                screenDialogs = screenDialogs,
                scope = scope,
            )

            1 -> RunTailSectionsResultPage(
                pagerState = pagerState,
                model = model,
                isRunning = isRunning,
                isRemote = isRemote,
                remoteHasUpscalers = remoteHasUpscalers,
                useImg2img = useImg2img,
                ultrafixReadiness = ultrafixReadiness,
                recentHistory = recentHistory,
                displayedFavorite = displayedFavorite,
                resultFlow = resultFlow,
                resultSave = resultSave,
                historyManager = historyManager,
                parameterState = parameterState,
                scope = scope,
            )

            2 -> RunTailSectionsHistoryPage(
                modelId = modelId,
                historyFilter = historyFilter,
                pagedHistory = pagedHistory,
                historyTotalCount = historyTotalCount,
                historySession = historySession,
                screenDialogs = screenDialogs,
            )
        }
    }
}
