package io.github.xororz.localdream.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import androidx.navigation.NavController
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.catalog.ModelCatalogRepository
import io.github.xororz.localdream.navigation.Screen
import io.github.xororz.localdream.utils.TempCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val APP_PREFS_NAME = "app_prefs"

/**
 * Stateful host for the Settings home: wires preferences, repositories,
 * effects and section callbacks into [SettingsHomeContent].
 */
@Composable
internal fun SettingsHomeScreen(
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

    val homeState = remember { SettingsHomeStateHolder() }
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
        homeState.applyLoaded(
            selectedSource = DownloadSourceOption.fromStored(generationPreferences.getSelectedSource()),
            baseUrl = generationPreferences.getBaseUrl(),
            remoteCatalogUrl = generationPreferences.getRemoteCatalogUrl(),
            hfToken = generationPreferences.getHfAccessToken(),
        )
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
        homeState.beginTagImport()
        scope.launch {
            homeState.completeTagImport(
                import = { tagRepository.importMainCsv(uri, uri.lastPathSegment) },
                successMessage = { lineCount ->
                    resources.getQuantityString(R.plurals.tag_import_success, lineCount, lineCount)
                },
                failureMessage = msgTagImportFailed,
                showMessage = { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                refreshInventory = { inventoryRepository.refresh() },
            )
        }
    }

    val translationCsvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        homeState.beginTagImport()
        scope.launch {
            homeState.completeTagImport(
                import = { tagRepository.importTranslationCsv(uri, uri.lastPathSegment) },
                successMessage = { lineCount ->
                    resources.getQuantityString(R.plurals.tag_import_success, lineCount, lineCount)
                },
                failureMessage = msgTagImportFailed,
                showMessage = { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                refreshInventory = { inventoryRepository.refresh() },
            )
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

    SettingsHomeContent(
        state = homeState,
        featureState = featureSettings,
        dictionaryState = tagDictState,
        catalogSyncStatus = catalogSyncStatus,
        showUpscaleEntry = showUpscaleEntry,
        includeModelStorage = ModelStorage.isChoiceShown(context),
        installedModelIds = {
            modelRepository.models.filter { it.isDownloaded }.map { it.id }.toSet()
        },
        onOpenUpscale = { navController.navigate(Screen.Upscale.createRoute()) },
        onOpenRemoteLink = { navController.navigate(Screen.RemoteLink.route) },
        onOpenAssets = onNavigateToAssets,
        onCustomBaseUrlFocusLost = {
            scope.launch {
                homeState.commitCustomBaseUrl(
                    saveBaseUrl = { generationPreferences.saveBaseUrl(it) },
                    refreshRepositories = {
                        modelRepository.refreshAllModels()
                        upscalerRepository.refreshBaseUrl()
                    },
                )
            }
        },
        onSourceSelected = { source ->
            homeState.selectSource(source)
            scope.launch {
                homeState.persistSourceSelection(
                    source = source,
                    persistSelectedSource = { generationPreferences.saveSelectedSource(it) },
                    persistBaseUrl = { generationPreferences.saveBaseUrl(it) },
                    refreshRepositories = {
                        modelRepository.refreshAllModels()
                        upscalerRepository.refreshBaseUrl()
                    },
                )
            }
        },
        onSyncCatalog = {
            homeState.beginCatalogSync()
            scope.launch {
                val res = catalogRepository.refreshRemoteCatalog(homeState.remoteCatalogUrlInput)
                homeState.finishCatalogSync()
                res.onSuccess {
                    modelRepository.refreshAllModels()
                    upscalerRepository.refreshAll()
                    inventoryRepository.refresh()
                    Toast.makeText(context, msgCatalogSyncSuccess, Toast.LENGTH_SHORT).show()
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
            homeState.beginCatalogSync()
            scope.launch {
                catalogRepository.clearRemoteCatalog()
                homeState.applyRemoteCatalogCleared()
                modelRepository.refreshAllModels()
                upscalerRepository.refreshAll()
                inventoryRepository.refresh()
                Toast.makeText(context, msgCatalogCleared, Toast.LENGTH_SHORT).show()
            }
        },
        onSaveHfToken = {
            scope.launch {
                generationPreferences.saveHfAccessToken(homeState.hfTokenInput)
                Toast.makeText(
                    context,
                    homeState.hfTokenSaveMessage(msgHfTokenSaved, msgHfTokenCleared),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onClearHfToken = {
            homeState.clearHfTokenInput()
            scope.launch {
                generationPreferences.saveHfAccessToken("")
                Toast.makeText(context, msgHfTokenCleared, Toast.LENGTH_SHORT).show()
            }
        },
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
        onCleanTemp = {
            scope.launch {
                val bytes = TempCleaner.scan(context)
                if (!homeState.offerCleanTemp(bytes)) {
                    Toast.makeText(context, msgCleanTempNone, Toast.LENGTH_SHORT).show()
                }
            }
        },
        onConfirmCleanTemp = {
            homeState.dismissCleanTempDialog()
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
        onModelsChanged = {
            scope.launch {
                modelRepository.refreshAllModels()
                upscalerRepository.refreshBaseUrl()
                inventoryRepository.refresh()
            }
        },
        modifier = modifier,
    )
}
