package io.github.xororz.localdream.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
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
import io.github.xororz.localdream.ui.components.BlockingProgressOverlay
import io.github.xororz.localdream.ui.components.SmoothCircularWavyProgressIndicator
import io.github.xororz.localdream.ui.screens.models.ModelArchFilter
import io.github.xororz.localdream.ui.screens.models.ModelDownloadBannerState
import io.github.xororz.localdream.ui.screens.models.ModelDownloadStatusCard
import io.github.xororz.localdream.ui.screens.models.ModelInstallFilter
import io.github.xororz.localdream.ui.screens.models.ModelListFilterStateHolder
import io.github.xororz.localdream.ui.screens.models.architectureFilterOptions
import io.github.xororz.localdream.ui.theme.Motion
import io.github.xororz.localdream.utils.LogCapture
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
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

@Composable
private fun DeleteConfirmDialog(
    selectedCount: Int,
    onConfirm: (keepHistory: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var keepHistory by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_model)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.delete_confirm, selectedCount))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = keepHistory,
                            role = Role.Checkbox,
                            onValueChange = { keepHistory = it },
                        ),
                ) {
                    Checkbox(
                        checked = keepHistory,
                        onCheckedChange = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.delete_keep_history),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.delete_keep_history_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(keepHistory) },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun RenameModelDialog(
    currentName: String,
    existingIds: Set<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(currentName) }
    // The id is the directory name: spaces are stripped, matching how custom
    // models are created. Validate against that derived id.
    val newId = name.replace(" ", "")
    val isBlank = newId.isEmpty()
    val isReserved = ModelRepository.isReservedModelId(newId, ModelStorage.ignoresCase(LocalContext.current))
    val isTaken = newId in existingIds
    val errorText = when {
        isReserved -> stringResource(R.string.custom_model_id_reserved)
        isTaken -> stringResource(R.string.rename_name_exists)
        else -> null
    }
    val canConfirm = !isBlank && !isReserved && !isTaken

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_model)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.rename_model_label)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = errorText != null,
                supportingText = errorText?.let { { Text(it) } },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (canConfirm) onConfirm(name) },
                enabled = canConfirm,
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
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

    var downloadingModel by remember { mutableStateOf<Model?>(null) }
    var currentProgress by remember { mutableStateOf<DownloadProgress?>(null) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    var showDownloadConfirm by remember { mutableStateOf<Model?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedModels by remember { mutableStateOf(setOf<Model>()) }

    // Ordered pinned ids; drives the pinned-first sort within each tab. Loaded
    // once and kept in sync as the user pins/unpins/renames.
    var pinnedIds by remember { mutableStateOf(PinnedModels.get(context)) }
    var renameTarget by remember { mutableStateOf<Model?>(null) }
    // Search box + install-status chip state for each model page.
    val filterHolder = remember { ModelListFilterStateHolder() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    var showCustomModelDialog by remember { mutableStateOf(false) }
    var showCustomNpuModelDialog by remember { mutableStateOf(false) }
    var showCustomDitModelDialog by remember { mutableStateOf(false) }
    var isConverting by remember { mutableStateOf(false) }
    var conversionProgress by remember { mutableStateOf("") }
    var extractByteProgress by remember { mutableStateOf<ExtractByteProgress?>(null) }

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
            when (state) {
                is ModelDownloadService.DownloadState.Downloading -> {
                    val model = modelRepository.models.find { it.id == state.modelId }
                    if (model != null) {
                        downloadingModel = model
                        currentProgress = DownloadProgress(
                            progress = state.progress,
                            downloadedBytes = state.downloadedBytes,
                            totalBytes = state.totalBytes,
                        )
                    }
                }

                is ModelDownloadService.DownloadState.Extracting -> {
                    val model = modelRepository.models.find { it.id == state.modelId }
                    if (model != null) {
                        downloadingModel = model
                        currentProgress = null
                    }
                }

                is ModelDownloadService.DownloadState.Success -> {
                    modelRepository.refreshModelState(state.modelId)
                    downloadingModel = null
                    currentProgress = null
                    // Fire-and-forget so the snackbar's display time does not
                    // block this collector from seeing further states.
                    scope.launch { snackbarHostState.showSnackbar(msgDownloadDone) }
                }

                is ModelDownloadService.DownloadState.Error -> {
                    downloadingModel = null
                    currentProgress = null
                    downloadError = state.message
                }

                is ModelDownloadService.DownloadState.Idle -> {
                    if (downloadingModel != null) {
                        downloadingModel = null
                        currentProgress = null
                    }
                }
            }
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

    if (isSelectionMode) {
        BackHandler {
            isSelectionMode = false
            selectedModels = emptySet()
        }
    }
    LaunchedEffect(downloadError) {
        downloadError?.let {
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = it,
                    duration = SnackbarDuration.Short,
                )
                downloadError = null
            }
        }
    }
    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text(stringResource(R.string.about_app)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                ) {
                    val mustReadText = stringResource(R.string.must_read)
                    val linkColor = MaterialTheme.colorScheme.primary

                    val annotatedString = buildAnnotatedString {
                        var position = 0
                        for (match in Regex("""https://\S+""").findAll(mustReadText)) {
                            append(mustReadText.substring(position, match.range.first))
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
                            position = match.range.last + 1
                        }
                        append(mustReadText.substring(position))
                    }

                    Text(
                        text = annotatedString,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text(stringResource(R.string.got_it))
                }
            },
        )
    }

    val capturedLogs = LogCapture.lastCapturedLogs.value
    if (capturedLogs != null) {
        AlertDialog(
            onDismissRequest = { LogCapture.consume() },
            title = { Text(stringResource(R.string.captured_logs_title)) },
            text = {
                if (capturedLogs.isBlank()) {
                    Text(stringResource(R.string.no_logs_captured))
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                MaterialTheme.shapes.extraSmall,
                            )
                            .padding(8.dp),
                    ) {
                        Text(
                            text = capturedLogs,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
                        .format(Date())
                    val filename = "local_dream_log_$timestamp.log"
                    scope.launch(Dispatchers.IO) {
                        val savedPath = try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                val values = ContentValues().apply {
                                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                                    put(
                                        MediaStore.Downloads.RELATIVE_PATH,
                                        Environment.DIRECTORY_DOWNLOADS + "/LocalDream",
                                    )
                                }
                                val resolver = context.contentResolver
                                val uri = resolver.insert(
                                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                                    values,
                                ) ?: throw java.io.IOException("MediaStore insert failed")
                                resolver.openOutputStream(uri)?.use { out ->
                                    out.write(capturedLogs.toByteArray(Charsets.UTF_8))
                                } ?: throw java.io.IOException("openOutputStream failed")
                                "Downloads/LocalDream/$filename"
                            } else {
                                val dir = File(
                                    Environment.getExternalStoragePublicDirectory(
                                        Environment.DIRECTORY_DOWNLOADS,
                                    ),
                                    "LocalDream",
                                )
                                if (!dir.exists()) dir.mkdirs()
                                val file = File(dir, filename)
                                FileOutputStream(file).use { out ->
                                    out.write(capturedLogs.toByteArray(Charsets.UTF_8))
                                }
                                file.absolutePath
                            }
                        } catch (e: Exception) {
                            Log.e("LogCapture", "save failed", e)
                            null
                        }
                        withContext(Dispatchers.Main) {
                            val msg = if (savedPath != null) {
                                msgLogSaved.format(savedPath)
                            } else {
                                msgLogSaveFailed
                            }
                            snackbarHostState.showSnackbar(msg)
                            LogCapture.consume()
                        }
                    }
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { LogCapture.consume() }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    if (showCustomModelDialog) {
        CustomModelDialog(
            context,
            onDismiss = { showCustomModelDialog = false },
            onModelAdded = { modelName, fileUri, clipSkip, loraFiles ->
                showCustomModelDialog = false
                scope.launch {
                    convertCustomModel(
                        context = context,
                        modelName = modelName,
                        fileUri = fileUri,
                        clipSkip = clipSkip,
                        loraFiles = loraFiles,
                        onProgress = { progress ->
                            conversionProgress = progress
                        },
                        onStart = {
                            isConverting = true
                        },
                        onSuccess = {
                            isConverting = false
                            scope.launch {
                                modelRepository.refreshAllModels()
                                snackbarHostState.showSnackbar(msgModelConversionSuccess)
                            }
                        },
                        onError = { error ->
                            isConverting = false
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

    if (showCustomNpuModelDialog) {
        CustomNpuModelDialog(
            context,
            onDismiss = { showCustomNpuModelDialog = false },
            onModelAdded = { modelName, zipUri ->
                showCustomNpuModelDialog = false
                scope.launch {
                    extractNpuModel(
                        context = context,
                        modelName = modelName,
                        zipUri = zipUri,
                        onProgress = { progress ->
                            conversionProgress = progress
                        },
                        onByteProgress = { extracted, total, fraction ->
                            extractByteProgress = ExtractByteProgress(extracted, total, fraction)
                        },
                        onStart = {
                            extractByteProgress = null
                            isConverting = true
                        },
                        onSuccess = {
                            isConverting = false
                            extractByteProgress = null
                            scope.launch {
                                modelRepository.refreshAllModels()
                                snackbarHostState.showSnackbar(msgNpuModelAddedSuccess)
                            }
                        },
                        onError = { error ->
                            isConverting = false
                            extractByteProgress = null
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

    if (showCustomDitModelDialog) {
        CustomDitModelDialog(
            context = context,
            existingIds = modelRepository.models.map { it.id }.toSet(),
            onDismiss = { showCustomDitModelDialog = false },
            onAssemble = { request ->
                showCustomDitModelDialog = false
                scope.launch {
                    isConverting = true
                    conversionProgress = request.modelName
                    val res = assembleCustomDitModel(
                        context = context,
                        request = request,
                        onProgress = { fileName -> conversionProgress = fileName },
                    )
                    isConverting = false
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

    if (showDeleteConfirm && selectedModels.isNotEmpty()) {
        DeleteConfirmDialog(
            selectedCount = selectedModels.size,
            onConfirm = { keepHistory ->
                showDeleteConfirm = false
                isSelectionMode = false

                scope.launch {
                    var successCount = 0
                    selectedModels.forEach { model ->
                        if (model.deleteModel(context, keepHistory)) {
                            successCount++
                        }
                    }

                    modelRepository.refreshAllModels()

                    snackbarHostState.showSnackbar(
                        if (successCount == selectedModels.size) {
                            msgDeleteSuccess
                        } else {
                            msgDeleteFailed
                        },
                    )

                    selectedModels = emptySet()
                }
            },
            onDismiss = {
                showDeleteConfirm = false
            },
        )
    }

    renameTarget?.let { model ->
        RenameModelDialog(
            currentName = model.name,
            existingIds = modelRepository.models.map { it.id }.toSet() - model.id,
            onConfirm = { newName ->
                renameTarget = null
                isSelectionMode = false
                selectedModels = emptySet()
                scope.launch {
                    val result = model.rename(context, newName)
                    if (result is RenameResult.Success) {
                        modelRepository.refreshAllModels()
                        pinnedIds = PinnedModels.get(context)
                        snackbarHostState.showSnackbar(msgRenameSuccess)
                    } else {
                        snackbarHostState.showSnackbar(msgRenameFailed)
                    }
                }
            },
            onDismiss = { renameTarget = null },
        )
    }

    showDownloadConfirm?.let { model ->
        DownloadModelConfirmDialog(
            model = model,
            isAnotherDownloadActive = downloadingModel != null,
            onConfirm = { variantOverrideKey ->
                showDownloadConfirm = null
                scope.launch {
                    if (variantOverrideKey != null) {
                        generationPreferences.saveModelVariantOverride(model.id, variantOverrideKey)
                        modelRepository.refreshAllModels()
                    }
                    if (downloadingModel == null) {
                        downloadingModel = model
                        currentProgress = null
                    }
                    model.startDownload(context, variantOverrideKey)
                }
            },
            onDismiss = { showDownloadConfirm = null },
        )
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Local Dream✨",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isSelectionMode) {
                                pluralStringResource(
                                    R.plurals.selected_items,
                                    selectedModels.size,
                                    selectedModels.size,
                                )
                            } else {
                                stringResource(R.string.available_models)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    if (isSelectionMode) {
                        IconButton(onClick = {
                            isSelectionMode = false
                            selectedModels = emptySet()
                        }) {
                            Icon(Icons.Default.Close, stringResource(R.string.cancel))
                        }
                    }
                },
                actions = {
                    if (isSelectionMode) {
                        if (selectedModels.isNotEmpty()) {
                            // Left to right: pin, rename (single custom only), delete.
                            val allPinned = selectedModels.all { it.id in pinnedIds }
                            IconButton(onClick = {
                                val ids = selectedModels.map { it.id }
                                if (allPinned) {
                                    PinnedModels.unpin(context, ids)
                                } else {
                                    PinnedModels.pin(context, ids)
                                }
                                pinnedIds = PinnedModels.get(context)
                                isSelectionMode = false
                                selectedModels = emptySet()
                            }) {
                                Icon(
                                    imageVector = if (allPinned) {
                                        Icons.Default.PushPin
                                    } else {
                                        Icons.Outlined.PushPin
                                    },
                                    contentDescription = stringResource(
                                        if (allPinned) {
                                            R.string.unpin_from_top
                                        } else {
                                            R.string.pin_to_top
                                        },
                                    ),
                                )
                            }

                            val singleSelected = selectedModels.singleOrNull()
                            if (singleSelected != null && singleSelected.isCustom) {
                                IconButton(onClick = { renameTarget = singleSelected }) {
                                    Icon(Icons.Default.Edit, stringResource(R.string.rename))
                                }
                            }

                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Default.Delete, stringResource(R.string.delete))
                            }
                        }
                    } else {
                        IconButton(onClick = { showHelpDialog = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Help,
                                contentDescription = stringResource(R.string.help),
                            )
                        }
                    }
                },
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
            OutlinedTextField(
                value = filterState.query,
                onValueChange = { filterHolder.setQuery(it) },
                placeholder = { Text(stringResource(R.string.model_search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = if (filterState.query.isNotEmpty()) {
                    {
                        IconButton(onClick = { filterHolder.setQuery("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(R.string.model_filter_clear),
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModelInstallFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = filterState.installFilter == filter,
                        onClick = { filterHolder.setInstallFilter(filter) },
                        label = {
                            Text(
                                text = stringResource(
                                    when (filter) {
                                        ModelInstallFilter.ALL -> R.string.model_filter_all

                                        ModelInstallFilter.INSTALLED ->
                                            R.string.model_filter_installed

                                        ModelInstallFilter.DOWNLOADABLE ->
                                            R.string.model_filter_downloadable
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            val activeDownload = downloadingModel?.let { model ->
                val progress = currentProgress
                ModelDownloadBannerState(
                    modelId = model.id,
                    modelName = model.name,
                    progress = progress?.progress,
                    downloadedBytes = progress?.downloadedBytes ?: 0L,
                    totalBytes = progress?.totalBytes ?: 0L,
                )
            }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            archOptions.forEach { arch ->
                                FilterChip(
                                    selected = effectiveArch == arch,
                                    onClick = { filterHolder.setArchFilter(arch) },
                                    label = {
                                        Text(
                                            text = stringResource(
                                                when (arch) {
                                                    ModelArchFilter.ALL ->
                                                        R.string.model_filter_all

                                                    ModelArchFilter.SD15 ->
                                                        R.string.model_arch_sd15

                                                    ModelArchFilter.SDXL ->
                                                        R.string.model_arch_sdxl

                                                    ModelArchFilter.ANIMA ->
                                                        R.string.model_arch_anima
                                                },
                                            ),
                                        )
                                    },
                                )
                            }
                        }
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
                                    onClick = { showCustomModelDialog = true },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (page == 1 && !remoteActive) {
                            item {
                                AddModelOutlinedCard(
                                    label = stringResource(R.string.add_custom_npu_model),
                                    accent = true,
                                    onClick = { showCustomNpuModelDialog = true },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (page == 2 && !remoteActive && DitEngine.isSupportedDevice()) {
                            item {
                                AddModelOutlinedCard(
                                    label = stringResource(R.string.add_custom_dit_model),
                                    accent = true,
                                    onClick = { showCustomDitModelDialog = true },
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
                                isSelected = selectedModels.contains(model),
                                isSelectionMode = isSelectionMode,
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
                                    if (isSelectionMode) {
                                        if (model.isDownloaded) {
                                            selectedModels = if (selectedModels.contains(model)) {
                                                selectedModels - model
                                            } else {
                                                selectedModels + model
                                            }

                                            if (selectedModels.isEmpty()) {
                                                isSelectionMode = false
                                            }
                                        }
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
                                    if (!remoteActive && model.isDownloaded && !isSelectionMode) {
                                        isSelectionMode = true
                                        selectedModels = setOf(model)
                                    }
                                },
                            )
                        }

                        if (models.isEmpty() && modelRepository.isLoaded) {
                            item {
                                var visible by remember { mutableStateOf(false) }
                                LaunchedEffect(Unit) { visible = true }
                                AnimatedVisibility(
                                    visible = visible,
                                    enter = fadeIn(animationSpec = Motion.Fade) + expandVertically(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SearchOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(48.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        val filterActive = filterHolder.state.isActive
                                        Text(
                                            text = if (filterActive) {
                                                stringResource(R.string.model_filter_no_match)
                                            } else {
                                                when (page) {
                                                    0 -> stringResource(R.string.no_cpu_models)
                                                    1 -> stringResource(R.string.no_npu_models)
                                                    else -> stringResource(R.string.no_dit_models)
                                                }
                                            },
                                            style = MaterialTheme.typography.bodyLarge,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (filterActive) {
                                            TextButton(onClick = { filterHolder.clear() }) {
                                                Text(stringResource(R.string.model_filter_clear))
                                            }
                                        }
                                    }
                                }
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

    BlockingProgressOverlay(visible = isConverting) {
        val byteProgress = extractByteProgress
        if (byteProgress != null) {
            SmoothCircularWavyProgressIndicator(
                progress = byteProgress.fraction,
                modifier = Modifier.size(72.dp),
            )
            Text(
                text = "${(byteProgress.fraction * 100).toInt()}%  ${formatBytes(byteProgress.extractedBytes)}",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            ContainedLoadingIndicator()
            Text(
                text = if (conversionProgress.isNotEmpty()) {
                    conversionProgress
                } else {
                    stringResource(R.string.converting)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

/**
 * Status strip shown above the tabs while connected-device mode is active:
 * which host the listed models come from, whether it is reachable, and the
 * refresh/disconnect actions.
 */
@Composable
private fun RemoteModeBanner(
    deviceName: String,
    online: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (online) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Devices,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (online) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.remote_banner_connected, deviceName),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (online) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                )
                if (!online) {
                    Text(
                        text = stringResource(R.string.remote_banner_offline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            TextButton(onClick = onRefresh, enabled = !refreshing) {
                Text(stringResource(R.string.remote_refresh_models_short))
            }
            TextButton(onClick = onDisconnect) {
                Text(stringResource(R.string.remote_disconnect))
            }
        }
    }
}

@Composable
fun TabPageIndicator(pageCount: Int, currentPage: Int, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        repeat(pageCount) { index ->
            val isSelected = currentPage == index
            val sizeFloat by animateFloatAsState(
                targetValue = if (isSelected) 10f else 8f,
                animationSpec = Motion.springExpressiveSpatial(),
                label = "IndicatorSize",
            )
            val color by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                animationSpec = tween(Motion.DurationMedium),
                label = "IndicatorColor",
            )
            Box(
                modifier = Modifier
                    .size(sizeFloat.dp)
                    .background(
                        color = color,
                        shape = CircleShape,
                    ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ModelCard(
    model: Model,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPinned: Boolean = false,
) {
    val isDisabledInSelection = !model.isDownloaded && isSelectionMode

    val elevation by animateFloatAsState(
        targetValue = if (isSelected) 4f else 1f,
        animationSpec = Motion.springExpressiveSpatial(),
        label = "CardElevationAnimation",
    )

    val targetContainer = when {
        isSelected -> MaterialTheme.colorScheme.secondaryContainer
        isDisabledInSelection -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val backgroundColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(Motion.DurationMedium, easing = Motion.Standard),
        label = "CardBackgroundColorAnimation",
    )

    val primaryContent = when {
        isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
        isDisabledInSelection -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryContent = when {
        isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
        isDisabledInSelection -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = backgroundColor,
            contentColor = primaryContent,
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = elevation.dp,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        // The clickable lives inside the card so its press/ripple indication is
        // clipped to the card's rounded shape. On the outer modifier the ripple
        // would render as a rectangle and show square corners on long-press.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (!isSelectionMode || model.isDownloaded) onClick()
                    },
                    onLongClick = {
                        if (model.isDownloaded && !isSelectionMode) onLongClick()
                    },
                ),
        ) {
            Badge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                containerColor = if (model.runOnCpu) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (model.runOnCpu) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
            ) {
                Text(
                    text = if (model.runOnCpu) "CPU" else "NPU",
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = stringResource(R.string.pin_to_top),
                            tint = primaryContent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Normal,
                        color = primaryContent,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = model.description,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = secondaryContent,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        InfoChip(
                            icon = Icons.Default.SdStorage,
                            label = model.approximateSize,
                            color = secondaryContent,
                        )
                        InfoChip(
                            icon = Icons.Default.AspectRatio,
                            label = if (model.runOnCpu) {
                                "128~512"
                            } else {
                                "${model.generationSize}×${model.generationSize}"
                            },
                            color = secondaryContent,
                        )
                    }

                    when {
                        model.isDownloaded -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val statusColor =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "downloaded",
                                        tint = statusColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.downloaded),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor,
                                    )
                                }
                            }
                        }

                        else -> {
                            InfoChip(
                                icon = Icons.Default.CloudDownload,
                                label = stringResource(R.string.download),
                                color = secondaryContent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoChip(icon: ImageVector, label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCustomModelButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    AddModelOutlinedCard(
        label = stringResource(R.string.add_custom_model),
        onClick = onClick,
        modifier = modifier,
        accent = false,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddModelOutlinedCard(label: String, onClick: () -> Unit, accent: Boolean, modifier: Modifier = Modifier) {
    val accentColor = if (accent) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = accentColor,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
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

@Immutable
data class ExtractByteProgress(val extractedBytes: Long, val totalCompressedBytes: Long, val fraction: Float)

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
