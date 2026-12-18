package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.documentfile.provider.DocumentFile
import androidx.navigation.NavController
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.*
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.navigation.Screen
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.ui.screens.models.AddCustomModelButton
import io.github.xororz.localdream.ui.screens.models.AddModelOutlinedCard
import io.github.xororz.localdream.ui.screens.models.CapturedLogsDialog
import io.github.xororz.localdream.ui.screens.models.DeleteConfirmDialog
import io.github.xororz.localdream.ui.screens.models.ModelArchFilter
import io.github.xororz.localdream.ui.screens.models.ModelArchFilterRow
import io.github.xororz.localdream.ui.screens.models.ModelCard
import io.github.xororz.localdream.ui.screens.models.ModelConversionOverlay
import io.github.xororz.localdream.ui.screens.models.ModelDownloadSessionStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelDownloadStatusCard
import io.github.xororz.localdream.ui.screens.models.ModelImportStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelInstallFilterRow
import io.github.xororz.localdream.ui.screens.models.ModelListEmptyState
import io.github.xororz.localdream.ui.screens.models.ModelListFilterStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelListHelpDialog
import io.github.xororz.localdream.ui.screens.models.ModelListSearchField
import io.github.xororz.localdream.ui.screens.models.ModelListTopBar
import io.github.xororz.localdream.ui.screens.models.ModelSelectionStateHolder
import io.github.xororz.localdream.ui.screens.models.RemoteModeBanner
import io.github.xororz.localdream.ui.screens.models.RenameModelDialog
import io.github.xororz.localdream.ui.screens.models.TabPageIndicator
import io.github.xororz.localdream.ui.screens.models.architectureFilterOptions
import io.github.xororz.localdream.ui.screens.models.saveCapturedLogs
import io.github.xororz.localdream.ui.theme.Motion
import io.github.xororz.localdream.utils.LogCapture
import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LoRAFile(val uri: Uri, val weight: Float = 1.0f)

private fun getCleanFileName(uri: Uri): String {
    val fileName = uri.lastPathSegment ?: "Unknown file"
    return if (fileName.startsWith("primary:")) {
        fileName.removePrefix("primary:")
    } else {
        fileName
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)
@Composable
fun ModelListScreen(navController: NavController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // String resources hoisted to composable scope (lint: LocalContextGetResourceValueCall).
    val msgDownloadDone = stringResource(R.string.download_done)
    val msgLogSaved = stringResource(R.string.log_saved)
    val msgLogSaveFailed = stringResource(R.string.log_save_failed)
    val msgModelConversionSuccess = stringResource(R.string.model_conversion_success)
    val msgModelConversionFailed = stringResource(R.string.model_conversion_failed)
    val msgNpuModelAddedSuccess = stringResource(R.string.npu_model_added_success)
    val msgNpuModelAddFailed = stringResource(R.string.npu_model_add_failed)
    val msgDeleteSuccess = stringResource(R.string.delete_success)
    val msgDeleteFailed = stringResource(R.string.delete_failed)
    val msgUnsupportNpu = stringResource(R.string.unsupport_npu)
    val msgRenameSuccess = stringResource(R.string.rename_success)
    val msgRenameFailed = stringResource(R.string.rename_failed)
    val msgRemoteOffline = stringResource(R.string.remote_banner_offline)

    val downloadSession = remember { ModelDownloadSessionStateHolder() }
    var showDownloadConfirm by remember { mutableStateOf<Model?>(null) }
    // Selection mode, selected models, pinned ids and rename/delete dialog state.
    val selection = remember { ModelSelectionStateHolder(PinnedModels.get(context)) }
    // Search box + install-status chip state for each model page.
    val filterHolder = remember { ModelListFilterStateHolder() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    val importState = remember { ModelImportStateHolder() }

    val modelRepository = remember { ModelRepository.getInstance(context) }
    val generationPreferences = remember { GenerationPreferences(context) }
    val upscalerRepository = remember { UpscalerRepository.getInstance(context) }
    val remoteRepository = remember { RemoteRepository.getInstance(context) }
    val inventoryRepository = remember { AssetInventoryRepository.getInstance(context) }
    // Connected-device mode: the list shows the host device's installed
    // models; all local management actions (download/import/delete/rename)
    // are hidden because they would act on this device's storage.
    val remoteActive = remoteRepository.isActive

    var showHelpDialog by remember { mutableStateOf(false) }

    val isFirstLaunch = remember {
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .getBoolean("is_first_launch", true)
    }

    // Collected (not keyed on the state) so a state transition cannot cancel
    // an in-flight handler: with LaunchedEffect(state) the Success snackbar
    // was dismissed early when the service reset to Idle two seconds later.
    LaunchedEffect(Unit) {
        ModelDownloadService.downloadState.collect { state ->
            downloadSession.onServiceState(
                serviceState = state,
                models = modelRepository.models,
                onSuccess = { modelId ->
                    modelRepository.refreshModelState(modelId)
                    // Fire-and-forget so the snackbar's display time does not
                    // block this collector from seeing further states.
                    scope.launch { snackbarHostState.showSnackbar(msgDownloadDone) }
                },
            )
        }
    }

    LaunchedEffect(Unit) {
        if (isFirstLaunch) {
            showHelpDialog = true
            // Written here instead of inside remember: composition may be
            // discarded, effects only run once it is committed.
            context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("is_first_launch", false) }
        }
        modelRepository.ensureLoaded()
        // Re-establish a saved device link and pull a fresh catalog; on
        // failure the offline banner offers a retry.
        remoteRepository.restore()
        if (remoteRepository.isActive) {
            remoteRepository.refresh()
        }
    }

    val listedModels = if (remoteActive) remoteRepository.models else modelRepository.models
    val pinnedIds = selection.pinnedIds
    val cpuModels = remember(listedModels, pinnedIds) {
        PinnedModels.sort(listedModels.filter { it.runOnCpu && !it.isDit }, pinnedIds)
    }
    val npuModels = remember(listedModels, pinnedIds) {
        PinnedModels.sort(listedModels.filter { !it.runOnCpu && !it.isDit }, pinnedIds)
    }
    val ditModels = remember(listedModels, pinnedIds) {
        PinnedModels.sort(listedModels.filter { it.isDit }, pinnedIds)
    }

    val tabTitles = listOf(
        stringResource(R.string.cpu_models),
        stringResource(R.string.npu_models),
        stringResource(R.string.dit_models),
    )

    val lastViewedPage = remember {
        val preferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        preferences.getInt("last_viewed_page", 0)
    }

    val pagerState = rememberPagerState(
        initialPage = lastViewedPage.coerceIn(tabTitles.indices),
        pageCount = { tabTitles.size },
    )

    LaunchedEffect(pagerState.currentPage) {
        val preferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        preferences.edit { putInt("last_viewed_page", pagerState.currentPage) }
    }

    if (selection.isSelectionMode) {
        BackHandler {
            selection.exitSelection()
        }
    }
    val downloadError = downloadSession.state.errorMessage
    LaunchedEffect(downloadError) {
        downloadError?.let { message ->
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short,
                )
                downloadSession.clearError(message)
            }
        }
    }
    if (showHelpDialog) {
        ModelListHelpDialog(onDismiss = { showHelpDialog = false })
    }

    val capturedLogs = LogCapture.lastCapturedLogs.value
    if (capturedLogs != null) {
        CapturedLogsDialog(
            logs = capturedLogs,
            onDismiss = { LogCapture.consume() },
            onSave = {
                scope.launch {
                    val savedPath = saveCapturedLogs(context, capturedLogs)
                    val msg = if (savedPath != null) {
                        msgLogSaved.format(savedPath)
                    } else {
                        msgLogSaveFailed
                    }
                    snackbarHostState.showSnackbar(msg)
                    LogCapture.consume()
                }
            },
        )
    }

    if (importState.state.showCustomModelDialog) {
        CustomModelDialog(
            context,
            onDismiss = { importState.dismissCustomModelDialog() },
            onModelAdded = { modelName, fileUri, clipSkip, loraFiles ->
                importState.dismissCustomModelDialog()
                scope.launch {
                    convertCustomModel(
                        context = context,
                        modelName = modelName,
                        fileUri = fileUri,
                        clipSkip = clipSkip,
                        loraFiles = loraFiles,
                        onProgress = { progress ->
                            importState.setConversionProgress(progress)
                        },
                        onStart = {
                            importState.startConversion()
                        },
                        onSuccess = {
                            importState.finishConversion()
                            scope.launch {
                                modelRepository.refreshAllModels()
                                snackbarHostState.showSnackbar(msgModelConversionSuccess)
                            }
                        },
                        onError = { error ->
                            importState.finishConversion()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    msgModelConversionFailed.format(error),
                                )
                            }
                        },
                    )
                }
            },
        )
    }

    if (importState.state.showCustomNpuModelDialog) {
        CustomNpuModelDialog(
            context,
            onDismiss = { importState.dismissCustomNpuModelDialog() },
            onModelAdded = { modelName, zipUri ->
                importState.dismissCustomNpuModelDialog()
                scope.launch {
                    extractNpuModel(
                        context = context,
                        modelName = modelName,
                        zipUri = zipUri,
                        onProgress = { progress ->
                            importState.setConversionProgress(progress)
                        },
                        onByteProgress = { extracted, total, fraction ->
                            importState.setExtractByteProgress(extracted, total, fraction)
                        },
                        onStart = {
                            importState.startNpuExtraction()
                        },
                        onSuccess = {
                            importState.finishNpuExtraction()
                            scope.launch {
                                modelRepository.refreshAllModels()
                                snackbarHostState.showSnackbar(msgNpuModelAddedSuccess)
                            }
                        },
                        onError = { error ->
                            importState.finishNpuExtraction()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    msgNpuModelAddFailed.format(error),
                                )
                            }
                        },
                    )
                }
            },
        )
    }

    if (importState.state.showCustomDitModelDialog) {
        CustomDitModelDialog(
            context = context,
            existingIds = modelRepository.models.map { it.id }.toSet(),
            onDismiss = { importState.dismissCustomDitModelDialog() },
            onAssemble = { request ->
                importState.dismissCustomDitModelDialog()
                scope.launch {
                    importState.startDitAssembly(request.modelName)
                    val res = assembleCustomDitModel(
                        context = context,
                        request = request,
                        onProgress = { fileName ->
                            importState.setConversionProgress(fileName)
                        },
                    )
                    importState.finishDitAssembly()
                    res.onSuccess {
                        modelRepository.refreshAllModels()
                        inventoryRepository.refresh()
                        snackbarHostState.showSnackbar(msgNpuModelAddedSuccess)
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(
                            msgNpuModelAddFailed.format(err.message ?: ""),
                        )
                    }
                }
            },
        )
    }

    if (selection.showDeleteConfirm && selection.selectedModels.isNotEmpty()) {
        DeleteConfirmDialog(
            selectedCount = selection.selectedCount,
            onConfirm = { keepHistory ->
                val modelsToDelete = selection.beginDelete()
                scope.launch {
                    var successCount = 0
                    modelsToDelete.forEach { model ->
                        if (model.deleteModel(context, keepHistory)) {
                            successCount++
                        }
                    }

                    modelRepository.refreshAllModels()

                    snackbarHostState.showSnackbar(
                        if (successCount == modelsToDelete.size) {
                            msgDeleteSuccess
                        } else {
                            msgDeleteFailed
                        },
                    )

                    selection.finishDelete()
                }
            },
            onDismiss = {
                selection.dismissDelete()
            },
        )
    }

    selection.renameTarget?.let { model ->
        RenameModelDialog(
            currentName = model.name,
            existingIds = modelRepository.models.map { it.id }.toSet() - model.id,
            onConfirm = { newName ->
                selection.consumeRename()
                scope.launch {
                    val result = model.rename(context, newName)
                    if (result is RenameResult.Success) {
                        modelRepository.refreshAllModels()
                        selection.updatePinnedIds(PinnedModels.get(context))
                        snackbarHostState.showSnackbar(msgRenameSuccess)
                    } else {
                        snackbarHostState.showSnackbar(msgRenameFailed)
                    }
                }
            },
            onDismiss = { selection.dismissRename() },
        )
    }

    showDownloadConfirm?.let { model ->
        DownloadModelConfirmDialog(
            model = model,
            isAnotherDownloadActive = downloadSession.state.isActive,
            onConfirm = { variantOverrideKey ->
                showDownloadConfirm = null
                scope.launch {
                    if (variantOverrideKey != null) {
                        generationPreferences.saveModelVariantOverride(model.id, variantOverrideKey)
                        modelRepository.refreshAllModels()
                    }
                    downloadSession.beginLocal(model)
                    model.startDownload(context, variantOverrideKey)
                }
            },
            onDismiss = { showDownloadConfirm = null },
        )
    }

    Scaffold(
        topBar = {
            ModelListTopBar(
                isSelectionMode = selection.isSelectionMode,
                selectedCount = selection.selectedCount,
                allSelectedPinned = selection.allSelectedPinned,
                canRename = selection.renameCandidate != null,
                onExitSelection = { selection.exitSelection() },
                onTogglePin = {
                    val ids = selection.selectedModels.map { it.id }
                    if (selection.allSelectedPinned) {
                        PinnedModels.unpin(context, ids)
                    } else {
                        PinnedModels.pin(context, ids)
                    }
                    selection.finishPinToggle(PinnedModels.get(context))
                },
                onRename = {
                    selection.renameCandidate?.let { selection.requestRename(it) }
                },
                onDelete = { selection.requestDelete() },
                onShowHelp = { showHelpDialog = true },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            if (remoteActive) {
                RemoteModeBanner(
                    deviceName = remoteRepository.connection?.deviceName ?: "",
                    online = remoteRepository.online,
                    refreshing = remoteRepository.refreshing,
                    onRefresh = { scope.launch { remoteRepository.refresh() } },
                    onDisconnect = { remoteRepository.disconnect() },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            val filterState = filterHolder.state
            ModelListSearchField(
                query = filterState.query,
                onQueryChange = { filterHolder.setQuery(it) },
                onClearQuery = { filterHolder.setQuery("") },
            )
            ModelInstallFilterRow(
                selected = filterState.installFilter,
                onSelect = { filterHolder.setInstallFilter(it) },
            )
            val activeDownload = downloadSession.state.toBannerState()
            ModelDownloadStatusCard(
                state = activeDownload,
                onCancel = {
                    activeDownload?.let { active ->
                        val cancelIntent = Intent(context, ModelDownloadService::class.java).apply {
                            action = ModelDownloadService.ACTION_CANCEL_DOWNLOAD
                            putExtra(ModelDownloadService.EXTRA_MODEL_ID, active.modelId)
                        }
                        context.startService(cancelIntent)
                    }
                },
            )
            PrimaryTabRow(
                selectedTabIndex = pagerState.currentPage,
                modifier = Modifier.fillMaxWidth(),
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(index)
                            }
                        },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        },
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
            ) { page ->
                val allModels = when (page) {
                    0 -> cpuModels
                    1 -> npuModels
                    else -> ditModels
                }
                val archOptions = architectureFilterOptions(allModels)
                val effectiveArch = filterState.archFilter
                    .takeIf { it in archOptions } ?: ModelArchFilter.ALL
                val models = filterHolder.filteredForPage(allModels)

                Column(modifier = Modifier.fillMaxSize()) {
                    if (archOptions.size > 1) {
                        ModelArchFilterRow(
                            options = archOptions,
                            selected = effectiveArch,
                            onSelect = { filterHolder.setArchFilter(it) },
                        )
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (page == 0 && !remoteActive) {
                            item {
                                AddCustomModelButton(
                                    onClick = { importState.openCustomModelDialog() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (page == 1 && !remoteActive) {
                            item {
                                AddModelOutlinedCard(
                                    label = stringResource(R.string.add_custom_npu_model),
                                    accent = true,
                                    onClick = { importState.openCustomNpuModelDialog() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (page == 2 && !remoteActive && DitEngine.isSupportedDevice()) {
                            item {
                                AddModelOutlinedCard(
                                    label = stringResource(R.string.add_custom_dit_model),
                                    accent = true,
                                    onClick = { importState.openCustomDitModelDialog() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        items(
                            items = models,
                            key = { model -> model.id },
                        ) { model ->
                            ModelCard(
                                model = model,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(Motion.DurationMedium),
                                    fadeOutSpec = tween(Motion.DurationMedium),
                                    placementSpec = Motion.springExpressiveSpatial(),
                                ),
                                isSelected = selection.selectedModels.contains(model),
                                isSelectionMode = selection.isSelectionMode,
                                isPinned = model.id in pinnedIds,
                                onClick = {
                                    if (remoteActive) {
                                        // The model runs on the host device, so this
                                        // device's SoC support is irrelevant; just
                                        // require the host to be reachable.
                                        if (remoteRepository.online) {
                                            navController.navigate(
                                                Screen.ModelRun.createRoute(model.id, remote = true),
                                            )
                                        } else {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(msgRemoteOffline)
                                            }
                                        }
                                        return@ModelCard
                                    }
                                    if (!Model.isDeviceSupported() && !model.runOnCpu && !model.isCustom) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(msgUnsupportNpu)
                                        }
                                        return@ModelCard
                                    }
                                    if (selection.isSelectionMode) {
                                        selection.toggleSelection(model)
                                    } else {
                                        if (!model.isDownloaded) {
                                            showDownloadConfirm = model
                                        } else {
                                            navController.navigate(Screen.ModelRun.createRoute(model.id))
                                        }
                                    }
                                },
                                onLongClick = {
                                    // Selection mode drives local file management
                                    // (pin/rename/delete); none of it applies to
                                    // the host's models.
                                    if (!remoteActive && model.isDownloaded && !selection.isSelectionMode) {
                                        selection.enterSelection(model)
                                    }
                                },
                            )
                        }

                        if (models.isEmpty() && modelRepository.isLoaded) {
                            item {
                                ModelListEmptyState(
                                    filterActive = filterHolder.state.isActive,
                                    page = page,
                                    onClearFilters = { filterHolder.clear() },
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                TabPageIndicator(
                    pageCount = pagerState.pageCount,
                    currentPage = pagerState.currentPage,
                )
            }
        }
    }

    ModelStorageMoveOverlay(onModelsChanged = {
        scope.launch {
            modelRepository.refreshAllModels()
            upscalerRepository.refreshBaseUrl()
            inventoryRepository.refresh()
        }
    })

    ModelConversionOverlay(
        isConverting = importState.state.isConverting,
        conversionProgress = importState.state.conversionProgress,
        extractByteProgress = importState.state.extractByteProgress,
    )
}

internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

@Composable
fun CustomNpuModelDialog(context: Context, onDismiss: () -> Unit, onModelAdded: (String, Uri) -> Unit) {
    var modelName by remember { mutableStateOf("") }
    var selectedZipUri by remember { mutableStateOf<Uri?>(null) }
    val isIdReserved = modelName.isNotBlank() &&
        ModelRepository.isReservedModelId(modelName.replace(" ", ""), ModelStorage.ignoresCase(context))

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let {
            selectedZipUri = it
            if (modelName.isBlank()) {
                getFileNameFromUri(context, it)?.let { fileName ->
                    modelName = fileName.substringBeforeLast(".").substringBefore("_qnn")
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_custom_npu_model)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val hintText = stringResource(R.string.custom_npu_model_hint)
                val linkColor = MaterialTheme.colorScheme.primary
                val hintAnnotated = buildAnnotatedString {
                    val urlRegex = Regex("https://[^\\s,，、。]+")
                    var lastIndex = 0
                    for (match in urlRegex.findAll(hintText)) {
                        append(hintText.substring(lastIndex, match.range.first))
                        withLink(
                            LinkAnnotation.Url(
                                url = match.value,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = linkColor,
                                        textDecoration = TextDecoration.Underline,
                                    ),
                                ),
                            ),
                        ) {
                            append(match.value)
                        }
                        lastIndex = match.range.last + 1
                    }
                    append(hintText.substring(lastIndex))
                }
                Text(
                    text = hintAnnotated,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text(stringResource(R.string.custom_model_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.custom_model_name_hint)) },
                    isError = isIdReserved,
                    supportingText = if (isIdReserved) {
                        { Text(stringResource(R.string.custom_model_id_reserved)) }
                    } else {
                        null
                    },
                )

                FilledTonalButton(
                    onClick = {
                        zipPickerLauncher.launch("application/zip")
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedZipUri?.let { stringResource(R.string.zip_file_selected) }
                            ?: stringResource(R.string.select_zip_file),
                    )
                }

                selectedZipUri?.let { uri ->
                    Text(
                        text = "Selected: ${getCleanFileName(uri)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (modelName.isNotBlank() && selectedZipUri != null && !isIdReserved) {
                        onModelAdded(modelName, selectedZipUri!!)
                    }
                },
                enabled = modelName.isNotBlank() && selectedZipUri != null && !isIdReserved,
            ) {
                Text(stringResource(R.string.add_model))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomModelDialog(
    context: Context,
    onDismiss: () -> Unit,
    onModelAdded: (String, Uri, Int, List<LoRAFile>) -> Unit,
) {
    var modelName by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var clipSkip by remember { mutableIntStateOf(1) }
    var selectedLoraFiles by remember { mutableStateOf<List<LoRAFile>>(emptyList()) }
    val isIdReserved = modelName.isNotBlank() &&
        ModelRepository.isReservedModelId(modelName.replace(" ", ""), ModelStorage.ignoresCase(context))

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let {
            selectedFileUri = it
            if (modelName.isBlank()) {
                getFileNameFromUri(context, it)?.let { fileName ->
                    modelName = fileName.substringBeforeLast(".")
                }
            }
        }
    }

    val loraPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let { picked ->
            if (selectedLoraFiles.none { it.uri == picked }) {
                selectedLoraFiles = selectedLoraFiles + LoRAFile(picked)
            }
        }
    }

    var savedLoras by remember { mutableStateOf<List<File>>(emptyList()) }
    var showSavedLoraPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        savedLoras = withContext(Dispatchers.IO) {
            val dir = ModelStorage.lorasDir(context)
            if (dir.isDirectory) {
                dir.listFiles()
                    ?.filter { it.isFile && it.extension.equals("safetensors", ignoreCase = true) }
                    ?.sortedBy { it.name.lowercase(Locale.ROOT) }
                    .orEmpty()
            } else {
                emptyList()
            }
        }
    }

    if (showSavedLoraPicker) {
        AlertDialog(
            onDismissRequest = { showSavedLoraPicker = false },
            title = { Text(stringResource(R.string.assets_lora_pick_from_library)) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(savedLoras, key = { it.absolutePath }) { file ->
                        val fileUri = Uri.fromFile(file)
                        Card(
                            onClick = {
                                if (selectedLoraFiles.none { it.uri == fileUri }) {
                                    selectedLoraFiles = selectedLoraFiles + LoRAFile(fileUri)
                                }
                                showSavedLoraPicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = file.nameWithoutExtension,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSavedLoraPicker = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_custom_model)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.custom_model_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text(stringResource(R.string.custom_model_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.custom_model_name_hint)) },
                    isError = isIdReserved,
                    supportingText = if (isIdReserved) {
                        { Text(stringResource(R.string.custom_model_id_reserved)) }
                    } else {
                        null
                    },
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(
                            ButtonGroupDefaults.ConnectedSpaceBetween,
                        ),
                    ) {
                        ToggleButton(
                            checked = clipSkip == 1,
                            onCheckedChange = { checked -> if (checked) clipSkip = 1 },
                            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Clip Skip 1")
                        }
                        ToggleButton(
                            checked = clipSkip == 2,
                            onCheckedChange = { checked -> if (checked) clipSkip = 2 },
                            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Clip Skip 2")
                        }
                    }
                    Text(
                        text = stringResource(R.string.clip_skip_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                FilledTonalButton(
                    onClick = {
                        filePickerLauncher.launch("application/octet-stream")
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedFileUri?.let { stringResource(R.string.file_selected) }
                            ?: stringResource(R.string.select_model_file),
                    )
                }

                selectedFileUri?.let { uri ->
                    Text(
                        text = "Selected: ${getCleanFileName(uri)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.lora_files_optional),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )

                    FilledTonalButton(
                        onClick = {
                            loraPickerLauncher.launch("application/octet-stream")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.add_lora_file))
                    }

                    if (savedLoras.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { showSavedLoraPicker = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.assets_lora_pick_from_library))
                        }
                    }

                    if (selectedLoraFiles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.selected_lora_files),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        selectedLoraFiles.forEachIndexed { index, loraFile ->
                            key(loraFile.uri.toString()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${index + 1}. ${getCleanFileName(loraFile.uri)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )

                                        IconButton(
                                            onClick = {
                                                selectedLoraFiles =
                                                    selectedLoraFiles.filterIndexed { i, _ -> i != index }
                                            },
                                            modifier = Modifier.size(24.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "delete",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.lora_weight),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))

                                        Slider(
                                            value = loraFile.weight,
                                            onValueChange = { newWeight ->
                                                selectedLoraFiles =
                                                    selectedLoraFiles.mapIndexed { i, file ->
                                                        if (i == index) file.copy(weight = newWeight) else file
                                                    }
                                            },
                                            valueRange = 0f..2f,
                                            steps = 39,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(24.dp),
                                        )

                                        Text(
                                            text = "%.2f".format(loraFile.weight),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(35.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (modelName.isNotBlank() && selectedFileUri != null && !isIdReserved) {
                        onModelAdded(modelName, selectedFileUri!!, clipSkip, selectedLoraFiles)
                    }
                },
                enabled = modelName.isNotBlank() && selectedFileUri != null && !isIdReserved,
            ) {
                Text(stringResource(R.string.add_model))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

private class CountingInputStream(delegate: java.io.InputStream) : java.io.FilterInputStream(delegate) {
    @Volatile
    var bytesRead: Long = 0L
        private set

    override fun read(): Int {
        val b = `in`.read()
        if (b != -1) bytesRead++
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = `in`.read(b, off, len)
        if (n > 0) bytesRead += n
        return n
    }
}

suspend fun extractNpuModel(
    context: Context,
    modelName: String,
    zipUri: Uri,
    onProgress: (String) -> Unit,
    onByteProgress: (extractedBytes: Long, totalCompressedBytes: Long, fraction: Float) -> Unit,
    onStart: () -> Unit,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) = withContext(Dispatchers.IO) {
    try {
        withContext(Dispatchers.Main) {
            onStart()
            onProgress(context.getString(R.string.preparing_npu_model))
        }

        val modelId = modelName.replace(" ", "")

        val modelsDir = Model.getModelsDir(context)
        if (!modelsDir.exists()) {
            modelsDir.mkdirs()
        }

        val modelDir = File(modelsDir, modelId)
        if (modelDir.exists()) {
            modelDir.deleteRecursively()
        }
        modelDir.mkdirs()

        val totalCompressedBytes: Long = try {
            context.contentResolver.openAssetFileDescriptor(zipUri, "r")?.use { it.length }
                ?: -1L
        } catch (_: Exception) {
            -1L
        }

        withContext(Dispatchers.Main) {
            onProgress(context.getString(R.string.extracting_zip_file))
        }

        val rawInputStream = context.contentResolver.openInputStream(zipUri)
            ?: throw Exception(context.getString(R.string.cannot_open_file))

        val countingStream = CountingInputStream(rawInputStream)
        val extractedBytesAtomic = AtomicLong(0L)

        coroutineScope {
            val progressJob = launch {
                while (isActive) {
                    delay(120L)
                    val fraction = if (totalCompressedBytes > 0) {
                        (countingStream.bytesRead.toFloat() / totalCompressedBytes)
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    onByteProgress(extractedBytesAtomic.get(), totalCompressedBytes, fraction)
                }
            }

            try {
                ZipInputStream(countingStream.buffered()).use { zipInputStream ->
                    var zipEntry = zipInputStream.nextEntry

                    while (zipEntry != null) {
                        if (!zipEntry.isDirectory) {
                            val fileName = zipEntry.name.substringAfterLast('/')

                            if (fileName.isNotEmpty() &&
                                !fileName.startsWith(".") &&
                                !fileName.startsWith("__MACOSX")
                            ) {
                                val outputFile = File(modelDir, fileName)

                                BufferedOutputStream(outputFile.outputStream()).use { outputStream ->
                                    val tracking = object : OutputStream() {
                                        override fun write(b: Int) {
                                            outputStream.write(b)
                                            extractedBytesAtomic.incrementAndGet()
                                        }
                                        override fun write(b: ByteArray, off: Int, len: Int) {
                                            outputStream.write(b, off, len)
                                            extractedBytesAtomic.addAndGet(len.toLong())
                                        }
                                    }
                                    zipInputStream.copyTo(tracking)
                                }
                            }
                        }
                        zipEntry = zipInputStream.nextEntry
                    }
                }
            } finally {
                progressJob.cancel()
            }
        }

        onByteProgress(extractedBytesAtomic.get(), totalCompressedBytes, 1f)

        if (modelId != "upscaler_anime" && modelId != "upscaler_realistic") {
            val npuCustomFile = File(modelDir, "npucustom")
            npuCustomFile.createNewFile()
        }

        withContext(Dispatchers.Main) {
            onSuccess()
        }
    } catch (e: Exception) {
        Log.e("NpuModelExtract", "Extraction failed", e)

        val modelId = modelName.replace(" ", "")
        val modelDir = File(Model.getModelsDir(context), modelId)
        if (modelDir.exists()) {
            modelDir.deleteRecursively()
        }

        withContext(Dispatchers.Main) {
            onError(e.message ?: context.getString(R.string.unknown_error))
        }
    }
}

suspend fun convertCustomModel(
    context: Context,
    modelName: String,
    fileUri: Uri,
    clipSkip: Int,
    loraFiles: List<LoRAFile>,
    onProgress: (String) -> Unit,
    onStart: () -> Unit,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) = withContext(Dispatchers.IO) {
    try {
        withContext(Dispatchers.Main) {
            onStart()
            onProgress(context.getString(R.string.preparing_model))
        }

        val modelId = modelName.replace(" ", "")

        val modelsDir = Model.getModelsDir(context)
        if (!modelsDir.exists()) {
            modelsDir.mkdirs()
        }

        val modelDir = File(modelsDir, modelId)
        if (modelDir.exists()) {
            modelDir.deleteRecursively()
        }
        modelDir.mkdirs()

        withContext(Dispatchers.Main) {
            onProgress(context.getString(R.string.copying_model_file))
        }

        val inputStream = context.contentResolver.openInputStream(fileUri)
            ?: throw Exception(context.getString(R.string.cannot_open_file))
        val modelFile = File(modelDir, "model.safetensors")

        inputStream.use { input ->
            modelFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        withContext(Dispatchers.Main) {
            onProgress(context.getString(R.string.copying_lora_files))
        }

        loraFiles.forEachIndexed { index, loraFile ->
            val loraInputStream = context.contentResolver.openInputStream(loraFile.uri)
                ?: throw Exception("Cannot open LoRA file ${index + 1}")
            val loraFileTarget = File(modelDir, "lora.${index + 1}.safetensors")
            val loraWeightFile = File(modelDir, "lora.${index + 1}.weight")

            loraInputStream.use { input ->
                loraFileTarget.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            loraWeightFile.writeText(loraFile.weight.toString())
        }

        withContext(Dispatchers.Main) {
            onProgress(context.getString(R.string.copying_base_files))
        }

        fun copyAssetsRecursively(assetPath: String, targetDir: File) {
            val assetManager = context.assets
            val assets = assetManager.list(assetPath) ?: emptyArray()

            if (assets.isEmpty()) {
                try {
                    val assetInputStream = assetManager.open(assetPath)
                    val fileName = assetPath.substringAfterLast("/")
                    val targetFile = File(targetDir, fileName)

                    assetInputStream.use { input ->
                        targetFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                } catch (e: Exception) {
                    Log.w("ModelConvert", "Could not copy asset: $assetPath", e)
                }
            } else {
                for (asset in assets) {
                    val subAssetPath = "$assetPath/$asset"
                    val subAssets = assetManager.list(subAssetPath) ?: emptyArray()

                    if (subAssets.isEmpty()) {
                        try {
                            val assetInputStream = assetManager.open(subAssetPath)
                            val targetFile = File(targetDir, asset)

                            assetInputStream.use { input ->
                                targetFile.outputStream().use { output ->
                                    input.copyTo(output)
                                }
                            }
                        } catch (e: Exception) {
                            Log.w(
                                "ModelConvert",
                                "Could not copy file: $subAssetPath",
                                e,
                            )
                        }
                    } else {
                        val subTargetDir = File(targetDir, asset)
                        subTargetDir.mkdirs()
                        copyAssetsRecursively(subAssetPath, subTargetDir)
                    }
                }
            }
        }

        copyAssetsRecursively("cvtbase", modelDir)

        withContext(Dispatchers.Main) {
            onProgress(context.getString(R.string.converting_model))
        }

        val nativeDir = context.applicationInfo.nativeLibraryDir
        val executableFile = File(nativeDir, "libstable_diffusion_core.so")

        if (!executableFile.exists()) {
            throw Exception("Executable not found: ${executableFile.absolutePath}")
        }

        var command = listOf(
            executableFile.absolutePath,
            "--convert",
            modelDir.absolutePath,
        )
        val clipSourceFile =
            File(modelDir, if (clipSkip == 2) "clip_skip_2.mnn" else "clip_skip_1.mnn")
        val clipTargetFile = File(modelDir, "clip_v2.mnn")
        clipSourceFile.copyTo(clipTargetFile, overwrite = true)
        if (clipSkip == 2) {
            command += listOf("--clip_skip_2")
        }
        val env = mutableMapOf<String, String>()
        val systemLibPaths = listOf(
            nativeDir,
            "/system/lib64",
            "/vendor/lib64",
            "/vendor/lib64/egl",
        ).joinToString(":")

        env["LD_LIBRARY_PATH"] = systemLibPaths
        env["DSP_LIBRARY_PATH"] = nativeDir

        val processBuilder = ProcessBuilder(command).apply {
            directory(File(nativeDir))
            redirectErrorStream(true)
            environment().putAll(env)
        }

        val process = processBuilder.start()

        process.inputStream.bufferedReader().use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                Log.i("ModelConvert", "Convert: $line")
                withContext(Dispatchers.Main) {
                    onProgress(context.getString(R.string.converting_with_line, line.orEmpty()))
                }
            }
        }

        val exitCode = process.waitFor()
        Log.i("ModelConvert", "Conversion process exited with code: $exitCode")

        val finishedFile = File(modelDir, "finished")
        if (finishedFile.exists()) {
            modelFile.delete()
            val clipSkip1File = File(modelDir, "clip_skip_1.mnn")
            if (clipSkip1File.exists()) {
                clipSkip1File.delete()
            }
            val clipSkip2File = File(modelDir, "clip_skip_2.mnn")
            if (clipSkip2File.exists()) {
                clipSkip2File.delete()
            }

            loraFiles.forEachIndexed { index, _ ->
                val loraFile = File(modelDir, "lora.${index + 1}.safetensors")
                val loraWeightFile = File(modelDir, "lora.${index + 1}.weight")
                if (loraFile.exists()) {
                    loraFile.delete()
                }
                if (loraWeightFile.exists()) {
                    loraWeightFile.delete()
                }
            }

            withContext(Dispatchers.Main) {
                onSuccess()
            }
        } else {
            modelDir.deleteRecursively()
            withContext(Dispatchers.Main) {
                onError(context.getString(R.string.conversion_need_sd15))
            }
        }
    } catch (e: Exception) {
        Log.e("ModelConvert", "Conversion failed", e)

        val modelId = modelName.replace(" ", "")
        val modelDir = File(Model.getModelsDir(context), modelId)
        if (modelDir.exists()) {
            modelDir.deleteRecursively()
        }

        withContext(Dispatchers.Main) {
            onError(e.message ?: context.getString(R.string.unknown_error))
        }
    }
}

private fun getFileNameFromUri(context: Context, uri: Uri): String? = try {
    when (uri.scheme) {
        "content" -> {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex != -1) {
                    cursor.getString(nameIndex)
                } else {
                    null
                }
            }
        }

        "file" -> {
            uri.lastPathSegment
        }

        else -> {
            DocumentFile.fromSingleUri(context, uri)?.name
        }
    }
} catch (e: Exception) {
    Log.e("GetFileName", "Get file name from uri failed", e)
    null
}
