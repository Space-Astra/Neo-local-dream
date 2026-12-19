package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.navigation.NavController
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.ImportResult
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.catalog.ModelCatalogRepository
import io.github.xororz.localdream.navigation.Screen
import io.github.xororz.localdream.ui.screens.settings.AppSettingsPreferenceKeys
import io.github.xororz.localdream.ui.screens.settings.AppearanceSection
import io.github.xororz.localdream.ui.screens.settings.DownloadSourceOption
import io.github.xororz.localdream.ui.screens.settings.DownloadSourceSection
import io.github.xororz.localdream.ui.screens.settings.FeatureSettingsSection
import io.github.xororz.localdream.ui.screens.settings.MaintenanceSection
import io.github.xororz.localdream.ui.screens.settings.RemoteCatalogSection
import io.github.xororz.localdream.ui.screens.settings.SettingsDialogHost
import io.github.xororz.localdream.ui.screens.settings.SettingsFeatureStateHolder
import io.github.xororz.localdream.ui.screens.settings.ToolsSection
import io.github.xororz.localdream.ui.screens.settings.readAppSettingsSnapshot
import io.github.xororz.localdream.ui.screens.settings.shouldShowUpscaleEntry
import io.github.xororz.localdream.utils.TempCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val APP_PREFS_NAME = "app_prefs"

/**
 * Standalone top-level Tools & Settings screen extracted from the legacy
 * ModelListScreen drawer overlay. Eliminates full-screen drawer recomposition
 * and surfaces Upscale, Device Link, Asset Center, Appearance, and Engine
 * controls directly.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    onNavigateToAssets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    val generationPreferences = remember { GenerationPreferences(context) }
    val modelRepository = remember { ModelRepository.getInstance(context) }
    val upscalerRepository = remember { UpscalerRepository.getInstance(context) }
    val remoteRepository = remember { RemoteRepository.getInstance(context) }
    val tagRepository = remember { TagAutocompleteRepository.getInstance(context) }
    val inventoryRepository = remember { AssetInventoryRepository.getInstance(context) }
    val catalogRepository = remember { ModelCatalogRepository.getInstance(context) }

    var selectedSource by remember { mutableStateOf(DownloadSourceOption.HUGGING_FACE) }
    var currentBaseUrl by remember {
        mutableStateOf(DownloadSourceOption.HUGGING_FACE.selectionBaseUrl)
    }
    var tempBaseUrl by remember {
        mutableStateOf(DownloadSourceOption.HUGGING_FACE.selectionBaseUrl)
    }
    var remoteCatalogUrlInput by remember { mutableStateOf("") }
    var hfTokenInput by remember { mutableStateOf("") }
    var catalogSyncing by remember { mutableStateOf(false) }
    val catalogSyncStatus by catalogRepository.syncStatus.collectAsState()

    val featureSettings = remember {
        SettingsFeatureStateHolder(
            persistBoolean = { key, value ->
                scope.launch(Dispatchers.IO) {
                    context.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
                        .edit { putBoolean(key, value) }
                }
            },
            persistPreviewStride = { value ->
                scope.launch(Dispatchers.IO) {
                    context.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
                        .edit {
                            putInt(AppSettingsPreferenceKeys.SHOW_DIFFUSION_STRIDE, value)
                        }
                }
            },
        )
    }

    var showHelpDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showCleanTempDialog by remember { mutableStateOf(false) }
    var tempScanBytes by remember { mutableLongStateOf(0L) }
    var tagImportInProgress by remember { mutableStateOf(false) }

    val tagDictState by tagRepository.state.collectAsState()
    val remoteActive = remoteRepository.isActive

    val msgTagImportFailed = stringResource(R.string.tag_import_failed)
    val msgCleanTempNone = stringResource(R.string.clean_temp_none)
    val msgCleanTempDone = stringResource(R.string.clean_temp_done)
    val msgCatalogSyncSuccess = stringResource(R.string.catalog_sync_success)
    val msgCatalogSyncFailed = stringResource(R.string.catalog_sync_failed)
    val msgCatalogCleared = stringResource(R.string.catalog_remote_cleared)
    val msgHfTokenSaved = stringResource(R.string.hf_token_saved)
    val msgHfTokenCleared = stringResource(R.string.hf_token_cleared)

    LaunchedEffect(Unit) {
        upscalerRepository.ensureLoaded()
        catalogRepository.getCatalog()
        selectedSource = DownloadSourceOption.fromStored(generationPreferences.getSelectedSource())
        currentBaseUrl = generationPreferences.getBaseUrl()
        tempBaseUrl = currentBaseUrl
        remoteCatalogUrlInput = generationPreferences.getRemoteCatalogUrl()
        hfTokenInput = generationPreferences.getHfAccessToken()
        val loaded = withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)
            readAppSettingsSnapshot(
                readBoolean = { key, defaultValue -> prefs.getBoolean(key, defaultValue) },
                readInt = { key, defaultValue -> prefs.getInt(key, defaultValue) },
            )
        }
        featureSettings.applyLoaded(loaded)
    }

    val mainCsvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        tagImportInProgress = true
        scope.launch {
            val result = tagRepository.importMainCsv(uri, uri.lastPathSegment)
            tagImportInProgress = false
            val message = when (result) {
                is ImportResult.Success -> resources.getQuantityString(
                    R.plurals.tag_import_success,
                    result.lineCount,
                    result.lineCount,
                )

                is ImportResult.Error -> msgTagImportFailed
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            inventoryRepository.refresh()
        }
    }

    val translationCsvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        tagImportInProgress = true
        scope.launch {
            val result = tagRepository.importTranslationCsv(uri, uri.lastPathSegment)
            tagImportInProgress = false
            val message = when (result) {
                is ImportResult.Success -> resources.getQuantityString(
                    R.plurals.tag_import_success,
                    result.lineCount,
                    result.lineCount,
                )

                is ImportResult.Error -> msgTagImportFailed
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            inventoryRepository.refresh()
        }
    }

    val hasLocalMnnUpscaler = upscalerRepository.upscalers.any { it.isDownloaded && it.isMnn }
    val isQualcommDevice = if (remoteActive) false else Model.isQualcommDevice()
    val showUpscaleEntry = shouldShowUpscaleEntry(
        remoteActive = remoteActive,
        hasRemoteUpscalers = remoteRepository.upscalerPaths.isNotEmpty(),
        isQualcommDevice = isQualcommDevice,
        hasLocalMnnUpscaler = hasLocalMnnUpscaler,
    )

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.tools_and_settings)) },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
            ) {
                item(key = "tools_section") {
                    ToolsSection(
                        showUpscaleEntry = showUpscaleEntry,
                        onOpenUpscale = { navController.navigate(Screen.Upscale.createRoute()) },
                        onOpenRemoteLink = { navController.navigate(Screen.RemoteLink.route) },
                        onOpenAssets = onNavigateToAssets,
                    )
                }

                item(key = "download_source_section") {
                    DownloadSourceSection(
                        selectedSource = selectedSource,
                        customBaseUrl = tempBaseUrl,
                        onCustomBaseUrlChange = { tempBaseUrl = it },
                        onCustomBaseUrlFocusLost = {
                            scope.launch {
                                if (tempBaseUrl.isNotEmpty() && tempBaseUrl != currentBaseUrl) {
                                    generationPreferences.saveBaseUrl(tempBaseUrl)
                                    currentBaseUrl = tempBaseUrl
                                    modelRepository.refreshAllModels()
                                    upscalerRepository.refreshBaseUrl()
                                }
                            }
                        },
                        onSourceSelected = { source ->
                            selectedSource = source
                            tempBaseUrl = source.selectionBaseUrl
                            if (source.isCustom) {
                                scope.launch {
                                    generationPreferences.saveSelectedSource(source.storedValue)
                                }
                            } else {
                                val newUrl = source.selectionBaseUrl
                                scope.launch {
                                    generationPreferences.saveSelectedSource(source.storedValue)
                                    generationPreferences.saveBaseUrl(newUrl)
                                    if (currentBaseUrl != newUrl) {
                                        currentBaseUrl = newUrl
                                        modelRepository.refreshAllModels()
                                        upscalerRepository.refreshBaseUrl()
                                    }
                                }
                            }
                        },
                    )
                }

                item(key = "remote_catalog_section") {
                    RemoteCatalogSection(
                        remoteCatalogUrlInput = remoteCatalogUrlInput,
                        onRemoteCatalogUrlInputChange = { remoteCatalogUrlInput = it },
                        catalogSyncing = catalogSyncing,
                        catalogSyncStatus = catalogSyncStatus,
                        hfTokenInput = hfTokenInput,
                        onHfTokenInputChange = { hfTokenInput = it },
                        onSyncCatalog = {
                            catalogSyncing = true
                            scope.launch {
                                val res = catalogRepository.refreshRemoteCatalog(remoteCatalogUrlInput)
                                catalogSyncing = false
                                res.onSuccess {
                                    modelRepository.refreshAllModels()
                                    upscalerRepository.refreshAll()
                                    inventoryRepository.refresh()
                                    Toast.makeText(
                                        context,
                                        msgCatalogSyncSuccess,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        msgCatalogSyncFailed.format(err.message ?: ""),
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            }
                        },
                        onClearCatalog = {
                            catalogSyncing = true
                            scope.launch {
                                catalogRepository.clearRemoteCatalog()
                                remoteCatalogUrlInput = ""
                                catalogSyncing = false
                                modelRepository.refreshAllModels()
                                upscalerRepository.refreshAll()
                                inventoryRepository.refresh()
                                Toast.makeText(
                                    context,
                                    msgCatalogCleared,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onSaveHfToken = {
                            scope.launch {
                                generationPreferences.saveHfAccessToken(hfTokenInput)
                                Toast.makeText(
                                    context,
                                    if (hfTokenInput.isBlank()) msgHfTokenCleared else msgHfTokenSaved,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onClearHfToken = {
                            hfTokenInput = ""
                            scope.launch {
                                generationPreferences.saveHfAccessToken("")
                                Toast.makeText(
                                    context,
                                    msgHfTokenCleared,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                }

                if (ModelStorage.isChoiceShown(context)) {
                    item(key = "model_storage_section") { ModelStorageSection() }
                }

                item(key = "appearance_section") { AppearanceSection() }

                item(key = "feature_settings_section") {
                    FeatureSettingsSection(
                        featureState = featureSettings,
                        dictionaryState = tagDictState,
                        tagImportInProgress = tagImportInProgress,
                        onImportMainCsv = { mainCsvPickerLauncher.launch("*/*") },
                        onImportTranslationCsv = { translationCsvPickerLauncher.launch("*/*") },
                        onClearMainCsv = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    tagRepository.clearMainCsv()
                                }
                                inventoryRepository.refresh()
                            }
                        },
                        onClearTranslationCsv = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    tagRepository.clearTranslationCsv()
                                }
                                inventoryRepository.refresh()
                            }
                        },
                    )
                }

                item(key = "maintenance_cards") {
                    MaintenanceSection(
                        onOpenBackup = { showBackupDialog = true },
                        onCleanTemp = {
                            scope.launch {
                                val bytes = TempCleaner.scan(context)
                                if (bytes <= 0L) {
                                    Toast.makeText(context, msgCleanTempNone, Toast.LENGTH_SHORT).show()
                                } else {
                                    tempScanBytes = bytes
                                    showCleanTempDialog = true
                                }
                            }
                        },
                        onOpenHelp = { showHelpDialog = true },
                    )
                }
            }
        }

        SettingsDialogHost(
            showBackupDialog = showBackupDialog,
            onDismissBackup = { showBackupDialog = false },
            installedModelIds = {
                modelRepository.models
                    .filter { it.isDownloaded }
                    .map { it.id }
                    .toSet()
            },
            showCleanTempDialog = showCleanTempDialog,
            tempScanBytes = tempScanBytes,
            onDismissCleanTemp = { showCleanTempDialog = false },
            onConfirmCleanTemp = {
                showCleanTempDialog = false
                scope.launch {
                    val freed = TempCleaner.clean(context)
                    inventoryRepository.refresh()
                    Toast.makeText(
                        context,
                        msgCleanTempDone.format(AssetInventoryRepository.formatBytes(freed)),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            showHelpDialog = showHelpDialog,
            onDismissHelp = { showHelpDialog = false },
        )

        ModelStorageMoveOverlay(
            onModelsChanged = {
                scope.launch {
                    modelRepository.refreshAllModels()
                    upscalerRepository.refreshBaseUrl()
                    inventoryRepository.refresh()
                }
            },
        )
    }
}
