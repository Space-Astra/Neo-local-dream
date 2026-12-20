package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.paging.compose.LazyPagingItems
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.remote.RemoteApiClient
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import io.github.xororz.localdream.ui.screens.PromptFieldController
import kotlinx.coroutines.CoroutineScope

/** String resources hoisted once for the run screen's hosts (lint: LocalContextGetResourceValueCall). */
@Immutable
internal data class RunRootMessages(
    val mediaPermissionHint: String,
    val backendFailed: String,
    val importNoParams: String,
    val upscaleFailed: String,
    val ultrafixFailed: String,
    val unknownError: String,
    val saveFailed: String,
    val img2imgFailed: String,
    val reportSuccess: String,
    val reportFailed: String,
    val noImageAvailable: String,
    val remoteSelectFailed: String,
)

/**
 * Stable Android environment and repositories of one run screen entry. Only
 * references and immutable snapshots live here; every mutable domain stays in
 * the holders carried by [RunRootHolders].
 */
@Stable
internal data class RunRootEnvironment(
    val context: Context,
    val scope: CoroutineScope,
    val coroutineScope: CoroutineScope,
    val modelId: String,
    val isRemote: Boolean,
    val model: Model?,
    val traits: RunRootModelTraits,
    val remoteClient: RemoteApiClient?,
    val backendHost: String,
    val generationPreferences: GenerationPreferences,
    val modelRepository: ModelRepository,
    val remoteRepository: RemoteRepository,
    val historyManager: HistoryManager,
    val presets: List<GenerationPresetEntity>,
    val upscalerRepository: UpscalerRepository,
    val upscalerPreferences: SharedPreferences,
    val pagerState: PagerState,
    val shellState: RunTailShellStateHolder,
    val knownModelIds: List<String>,
    val knownSchedulers: List<String>,
    val knownSizes: List<String>,
    val remoteHasUpscalers: Boolean,
    val serviceState: GenerationState,
    val backendState: BackendService.BackendState,
    val messages: RunRootMessages,
)

/**
 * State holders, coordinators and pickers of the run screen. Every object is
 * remembered with the same keys the screen used before the extraction, so the
 * wiring stays the single place where those owners are created.
 */
@Stable
internal data class RunRootHolders(
    val historySession: HistorySessionStateHolder,
    val historyState: HistorySessionState,
    val resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    val resultState: RunFlowResultState<Bitmap, Uri, AndroidRect>,
    val resultSave: RunBodyResultSaveCoordinator,
    val generationFlow: RunGenerationStateHolder,
    val generationState: RunGenerationState,
    val generationCoordinator: RunGenerationCoordinator,
    val screenDialogs: RunScreenDialogsStateHolder,
    val dialogsState: RunScreenDialogsState,
    val editFlow: RunCleanupAndroidEditFlow,
    val core: RunCoreInputs,
    val promptField: PromptFieldController,
    val negativePromptField: PromptFieldController,
    val parameterState: GenerationParameterStateHolder,
    val shareParamsHolder: ShareParamsStateHolder,
    val mediaPickers: RunBodyMediaPickerActions,
    val ultrafixReadiness: UltrafixReadiness,
)

/**
 * Read-only Compose snapshots consumed by the explicit-parameter hosts: live
 * parameter controls, generation flags and the history feeds. They are
 * re-read on every composition by [rememberRunRootState].
 */
@Stable
internal data class RunRootSnapshots(
    val cfg: Float,
    val aspectRatio: String,
    val currentWidth: Int,
    val currentHeight: Int,
    val ultrafixSteps: Float,
    val ultrafixDenoiseSteps: Int,
    val ultrafixQualityDenoise: Boolean,
    val isRunning: Boolean,
    val errorMessage: String?,
    val isCheckingBackend: Boolean,
    val backendReady: Boolean,
    val returnedSeed: Long?,
    val backendRestartTrigger: Int,
    val hasInitialized: Boolean,
    val historyFilter: HistoryFilter,
    val pagedHistory: LazyPagingItems<HistoryItem>,
    val historyTotalCount: Int,
    val recentHistory: List<HistoryItem>,
    val displayedFavorite: Boolean?,
)

/**
 * Container returned by [rememberRunRootState] and passed as one stable value to
 * [RunRootContent] and its hosts. Grouping the environment, holders and
 * snapshots keeps every host call site well below the previous long parameter
 * lists while leaving ownership of each domain unchanged.
 */
@Stable
internal data class RunRootState(
    val env: RunRootEnvironment,
    val holders: RunRootHolders,
    val snapshots: RunRootSnapshots,
)
