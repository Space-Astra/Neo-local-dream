package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.navigation.NavController
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DarkModePreference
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
import io.github.xororz.localdream.ui.theme.LocalThemeController
import io.github.xororz.localdream.ui.theme.ThemePreset
import io.github.xororz.localdream.ui.theme.scheme
import io.github.xororz.localdream.utils.TempCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    var selectedSource by remember { mutableStateOf("huggingface") }
    var currentBaseUrl by remember { mutableStateOf("https://huggingface.co/") }
    var tempBaseUrl by remember { mutableStateOf("https://huggingface.co/") }
    var remoteCatalogUrlInput by remember { mutableStateOf("") }
    var hfTokenInput by remember { mutableStateOf("") }
    var catalogSyncing by remember { mutableStateOf(false) }
    val catalogSyncStatus by catalogRepository.syncStatus.collectAsState()

    var useImg2img by remember { mutableStateOf(true) }
    var showProcess by remember { mutableStateOf(false) }
    var previewStride by remember { mutableFloatStateOf(1f) }
    var captureLogs by remember { mutableStateOf(false) }
    var listenOnAllAddresses by remember { mutableStateOf(false) }
    var enableTagAutocomplete by remember { mutableStateOf(true) }
    var sdxlLowRam by remember { mutableStateOf(true) }
    var animaLowRam by remember { mutableStateOf(true) }
    var animaSeqDit by remember { mutableStateOf(false) }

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
        selectedSource = generationPreferences.getSelectedSource()
        currentBaseUrl = generationPreferences.getBaseUrl()
        tempBaseUrl = currentBaseUrl
        remoteCatalogUrlInput = generationPreferences.getRemoteCatalogUrl()
        hfTokenInput = generationPreferences.getHfAccessToken()
        val loaded = withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            AppSettingsSnapshot(
                useImg2img = prefs.getBoolean("use_img2img", true),
                showProcess = prefs.getBoolean("show_diffusion_process", false),
                previewStride = prefs.getInt("show_diffusion_stride", 1).toFloat(),
                captureLogs = prefs.getBoolean("enable_log_capture", false),
                listenOnAllAddresses = prefs.getBoolean("listen_on_all_addresses", false),
                enableTagAutocomplete = prefs.getBoolean("enable_tag_autocomplete", true),
                sdxlLowRam = prefs.getBoolean("sdxl_lowram", true),
                animaLowRam = prefs.getBoolean("anima_lowram", true),
                animaSeqDit = prefs.getBoolean("anima_seq_dit", false),
            )
        }
        useImg2img = loaded.useImg2img
        showProcess = loaded.showProcess
        previewStride = loaded.previewStride
        captureLogs = loaded.captureLogs
        listenOnAllAddresses = loaded.listenOnAllAddresses
        enableTagAutocomplete = loaded.enableTagAutocomplete
        sdxlLowRam = loaded.sdxlLowRam
        animaLowRam = loaded.animaLowRam
        animaSeqDit = loaded.animaSeqDit
    }

    fun writeBoolPref(key: String, value: Boolean) {
        scope.launch(Dispatchers.IO) {
            context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean(key, value) }
        }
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
    val showUpscaleEntry = if (remoteActive) {
        remoteRepository.upscalerPaths.isNotEmpty()
    } else {
        Model.isQualcommDevice() || hasLocalMnnUpscaler
    }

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
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            icon = Icons.Default.Build,
                            title = stringResource(R.string.tools_section),
                        )
                        if (showUpscaleEntry) {
                            ToolActionCard(
                                icon = Icons.Default.AutoFixHigh,
                                title = stringResource(R.string.image_upscale),
                                subtitle = stringResource(R.string.tools_upscale_desc),
                                onClick = { navController.navigate(Screen.Upscale.createRoute()) },
                            )
                        }
                        ToolActionCard(
                            icon = Icons.Default.Devices,
                            title = stringResource(R.string.remote_link),
                            subtitle = stringResource(R.string.tools_remote_desc),
                            onClick = { navController.navigate(Screen.RemoteLink.route) },
                        )
                        ToolActionCard(
                            icon = Icons.Default.Inventory2,
                            title = stringResource(R.string.assets_title),
                            subtitle = stringResource(R.string.tools_assets_shortcut_desc),
                            onClick = onNavigateToAssets,
                        )
                    }
                }

                item(key = "download_source_section") {
                    Column {
                        SectionHeader(
                            icon = Icons.Default.CloudDownload,
                            title = stringResource(R.string.download_source),
                        )
                        Text(
                            stringResource(R.string.download_settings_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )

                        var expanded by remember { mutableStateOf(false) }
                        val focusRequester = remember { FocusRequester() }

                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded },
                        ) {
                            OutlinedTextField(
                                value = when (selectedSource) {
                                    "huggingface" -> "https://huggingface.co/"
                                    "hf-mirror" -> "https://hf-mirror.com/"
                                    else -> tempBaseUrl
                                },
                                onValueChange = {
                                    if (selectedSource == "custom") tempBaseUrl = it
                                },
                                label = { Text(stringResource(R.string.download_from)) },
                                readOnly = selectedSource != "custom",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(
                                        ExposedDropdownMenuAnchorType.PrimaryEditable,
                                        enabled = true,
                                    )
                                    .focusRequester(focusRequester)
                                    .onFocusChanged { focusState ->
                                        if (!focusState.isFocused && selectedSource == "custom") {
                                            scope.launch {
                                                if (tempBaseUrl.isNotEmpty() && tempBaseUrl != currentBaseUrl) {
                                                    generationPreferences.saveBaseUrl(tempBaseUrl)
                                                    currentBaseUrl = tempBaseUrl
                                                    modelRepository.refreshAllModels()
                                                    upscalerRepository.refreshBaseUrl()
                                                }
                                            }
                                        }
                                    },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                                },
                                singleLine = true,
                            )

                            LaunchedEffect(selectedSource) {
                                if (selectedSource == "custom") {
                                    focusRequester.requestFocus()
                                }
                            }

                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.source_huggingface)) },
                                    onClick = {
                                        selectedSource = "huggingface"
                                        val newUrl = "https://huggingface.co/"
                                        tempBaseUrl = newUrl
                                        expanded = false
                                        scope.launch {
                                            generationPreferences.saveSelectedSource("huggingface")
                                            generationPreferences.saveBaseUrl(newUrl)
                                            if (currentBaseUrl != newUrl) {
                                                currentBaseUrl = newUrl
                                                modelRepository.refreshAllModels()
                                                upscalerRepository.refreshBaseUrl()
                                            }
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.source_hf_mirror)) },
                                    onClick = {
                                        selectedSource = "hf-mirror"
                                        val newUrl = "https://hf-mirror.com/"
                                        tempBaseUrl = newUrl
                                        expanded = false
                                        scope.launch {
                                            generationPreferences.saveSelectedSource("hf-mirror")
                                            generationPreferences.saveBaseUrl(newUrl)
                                            if (currentBaseUrl != newUrl) {
                                                currentBaseUrl = newUrl
                                                modelRepository.refreshAllModels()
                                                upscalerRepository.refreshBaseUrl()
                                            }
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.source_custom)) },
                                    onClick = {
                                        selectedSource = "custom"
                                        tempBaseUrl = "https://"
                                        expanded = false
                                        scope.launch {
                                            generationPreferences.saveSelectedSource("custom")
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                item(key = "remote_catalog_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            icon = Icons.Default.CloudDownload,
                            title = stringResource(R.string.catalog_remote_title),
                        )
                        Text(
                            text = stringResource(R.string.catalog_remote_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = remoteCatalogUrlInput,
                            onValueChange = { remoteCatalogUrlInput = it },
                            label = { Text(stringResource(R.string.catalog_remote_url_label)) },
                            placeholder = { Text("https://example.com/model_catalog.json") },
                            singleLine = true,
                            enabled = !catalogSyncing,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (catalogSyncStatus.hasRemoteCache) {
                            Text(
                                text = stringResource(
                                    R.string.catalog_remote_status,
                                    catalogSyncStatus.remoteModelCount,
                                    catalogSyncStatus.remoteUpdatedAt ?: "-",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!catalogSyncStatus.lastError.isNullOrBlank()) {
                            Text(
                                text = catalogSyncStatus.lastError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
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
                                enabled = !catalogSyncing && remoteCatalogUrlInput.isNotBlank(),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.catalog_sync_action))
                            }
                            if (catalogSyncStatus.hasRemoteCache || remoteCatalogUrlInput.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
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
                                    enabled = !catalogSyncing,
                                ) {
                                    Text(stringResource(R.string.catalog_clear_action))
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            text = stringResource(R.string.hf_token_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.hf_token_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = hfTokenInput,
                            onValueChange = { hfTokenInput = it },
                            label = { Text(stringResource(R.string.hf_token_label)) },
                            placeholder = { Text("hf_...") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        generationPreferences.saveHfAccessToken(hfTokenInput)
                                        Toast.makeText(
                                            context,
                                            if (hfTokenInput.isBlank()) msgHfTokenCleared else msgHfTokenSaved,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.confirm))
                            }
                            if (hfTokenInput.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        hfTokenInput = ""
                                        scope.launch {
                                            generationPreferences.saveHfAccessToken("")
                                            Toast.makeText(context, msgHfTokenCleared, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.tag_clear))
                                }
                            }
                        }
                    }
                }

                if (ModelStorage.isChoiceShown(context)) {
                    item(key = "model_storage_section") { ModelStorageSection() }
                }

                item(key = "appearance_section") { AppearanceSection() }

                item(key = "feature_settings_section") {
                    Column {
                        SectionHeader(
                            icon = Icons.Default.Tune,
                            title = stringResource(R.string.feature_settings),
                        )
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                        ) {
                            SwitchSettingRow(
                                title = "img2img",
                                description = stringResource(R.string.img2img_hint),
                                checked = useImg2img,
                                onCheckedChange = {
                                    useImg2img = it
                                    writeBoolPref("use_img2img", it)
                                },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchSettingRow(
                                title = stringResource(R.string.show_process),
                                description = stringResource(R.string.show_process_hint),
                                checked = showProcess,
                                onCheckedChange = {
                                    showProcess = it
                                    writeBoolPref("show_diffusion_process", it)
                                },
                            )
                            AnimatedVisibility(visible = showProcess) {
                                Column {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.preview_stride),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            pluralStringResource(
                                                R.plurals.preview_stride_hint,
                                                previewStride.toInt(),
                                                previewStride.toInt(),
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Slider(
                                            value = previewStride,
                                            onValueChange = { previewStride = it },
                                            onValueChangeFinished = {
                                                val v = previewStride.toInt()
                                                scope.launch(Dispatchers.IO) {
                                                    context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                                                        .edit { putInt("show_diffusion_stride", v) }
                                                }
                                            },
                                            valueRange = 1f..10f,
                                            steps = 8,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchSettingRow(
                                title = stringResource(R.string.capture_logs),
                                description = stringResource(R.string.capture_logs_hint),
                                checked = captureLogs,
                                onCheckedChange = {
                                    captureLogs = it
                                    writeBoolPref("enable_log_capture", it)
                                },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchSettingRow(
                                title = stringResource(R.string.tag_autocomplete),
                                description = stringResource(R.string.tag_autocomplete_hint),
                                checked = enableTagAutocomplete,
                                onCheckedChange = {
                                    enableTagAutocomplete = it
                                    writeBoolPref("enable_tag_autocomplete", it)
                                },
                            )
                            AnimatedVisibility(visible = enableTagAutocomplete) {
                                Column {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.tag_main_dictionary),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = if (tagDictState.mainImported) {
                                                pluralStringResource(
                                                    R.plurals.tag_imported_status,
                                                    tagDictState.mainEntryCount,
                                                    tagDictState.mainFileName ?: "",
                                                    tagDictState.mainEntryCount,
                                                )
                                            } else {
                                                stringResource(R.string.tag_main_dictionary_hint)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Button(
                                                onClick = { mainCsvPickerLauncher.launch("*/*") },
                                                enabled = !tagImportInProgress,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    stringResource(
                                                        if (tagDictState.mainImported) {
                                                            R.string.tag_reimport
                                                        } else {
                                                            R.string.tag_import
                                                        },
                                                    ),
                                                )
                                            }
                                            if (tagDictState.mainImported) {
                                                OutlinedButton(
                                                    onClick = {
                                                        scope.launch {
                                                            withContext(Dispatchers.IO) {
                                                                tagRepository.clearMainCsv()
                                                            }
                                                            inventoryRepository.refresh()
                                                        }
                                                    },
                                                    enabled = !tagImportInProgress,
                                                ) {
                                                    Text(stringResource(R.string.tag_clear))
                                                }
                                            }
                                        }

                                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                        Text(
                                            text = stringResource(R.string.tag_translation_dictionary),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = if (tagDictState.translationImported) {
                                                pluralStringResource(
                                                    R.plurals.tag_imported_status,
                                                    tagDictState.translationEntryCount,
                                                    tagDictState.translationFileName ?: "",
                                                    tagDictState.translationEntryCount,
                                                )
                                            } else {
                                                stringResource(R.string.tag_translation_dictionary_hint)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Button(
                                                onClick = { translationCsvPickerLauncher.launch("*/*") },
                                                enabled = !tagImportInProgress,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    stringResource(
                                                        if (tagDictState.translationImported) {
                                                            R.string.tag_reimport
                                                        } else {
                                                            R.string.tag_import
                                                        },
                                                    ),
                                                )
                                            }
                                            if (tagDictState.translationImported) {
                                                OutlinedButton(
                                                    onClick = {
                                                        scope.launch {
                                                            withContext(Dispatchers.IO) {
                                                                tagRepository.clearTranslationCsv()
                                                            }
                                                            inventoryRepository.refresh()
                                                        }
                                                    },
                                                    enabled = !tagImportInProgress,
                                                ) {
                                                    Text(stringResource(R.string.tag_clear))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchSettingRow(
                                title = stringResource(R.string.sdxl_lowram),
                                description = stringResource(R.string.sdxl_lowram_hint),
                                checked = sdxlLowRam,
                                onCheckedChange = {
                                    sdxlLowRam = it
                                    writeBoolPref("sdxl_lowram", it)
                                },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchSettingRow(
                                title = stringResource(R.string.anima_lowram),
                                description = stringResource(R.string.anima_lowram_hint),
                                checked = animaLowRam,
                                onCheckedChange = {
                                    animaLowRam = it
                                    writeBoolPref("anima_lowram", it)
                                },
                            )
                            AnimatedVisibility(visible = animaLowRam) {
                                Column {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    SwitchSettingRow(
                                        title = stringResource(R.string.anima_seq_dit),
                                        description = stringResource(R.string.anima_seq_dit_hint),
                                        checked = animaSeqDit,
                                        onCheckedChange = {
                                            animaSeqDit = it
                                            writeBoolPref("anima_seq_dit", it)
                                        },
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchSettingRow(
                                title = stringResource(R.string.listen_on_all_addresses),
                                description = stringResource(R.string.listen_on_all_addresses_hint),
                                checked = listenOnAllAddresses,
                                onCheckedChange = {
                                    listenOnAllAddresses = it
                                    writeBoolPref("listen_on_all_addresses", it)
                                },
                            )
                        }
                    }
                }

                item(key = "maintenance_cards") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingNavCard(
                            icon = Icons.Default.SettingsBackupRestore,
                            label = stringResource(R.string.backup_restore),
                            onClick = { showBackupDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SettingNavCard(
                            icon = Icons.Default.CleaningServices,
                            label = stringResource(R.string.clean_temp_files),
                            onClick = {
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
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SettingNavCard(
                            icon = Icons.AutoMirrored.Filled.Help,
                            label = stringResource(R.string.help),
                            onClick = { showHelpDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        if (showBackupDialog) {
            DataBackupDialog(
                installedModelIds = modelRepository.models
                    .filter { it.isDownloaded }
                    .map { it.id }
                    .toSet(),
                onDismiss = { showBackupDialog = false },
            )
        }

        if (showCleanTempDialog) {
            AlertDialog(
                onDismissRequest = { showCleanTempDialog = false },
                title = { Text(stringResource(R.string.clean_temp_files)) },
                text = {
                    Text(
                        stringResource(
                            R.string.clean_temp_confirm,
                            AssetInventoryRepository.formatBytes(tempScanBytes),
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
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
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text(stringResource(R.string.confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCleanTempDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        if (showHelpDialog) {
            AlertDialog(
                onDismissRequest = { showHelpDialog = false },
                title = { Text(stringResource(R.string.about_app)) },
                text = { Text(stringResource(R.string.must_read)) },
                confirmButton = {
                    TextButton(onClick = { showHelpDialog = false }) {
                        Text(stringResource(R.string.got_it))
                    }
                },
            )
        }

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

private data class AppSettingsSnapshot(
    val useImg2img: Boolean,
    val showProcess: Boolean,
    val previewStride: Float,
    val captureLogs: Boolean,
    val listenOnAllAddresses: Boolean,
    val enableTagAutocomplete: Boolean,
    val sdxlLowRam: Boolean,
    val animaLowRam: Boolean,
    val animaSeqDit: Boolean,
)

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun ToolActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SettingNavCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SwitchSettingRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppearanceSection() {
    val themeController = LocalThemeController.current
    val state = themeController.state
    val dynamicColorSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isDark = when (state.darkMode) {
        DarkModePreference.SYSTEM -> isSystemInDarkTheme()
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
    }

    Column {
        SectionHeader(
            icon = Icons.Default.Palette,
            title = stringResource(R.string.appearance),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            if (dynamicColorSupported) {
                SwitchSettingRow(
                    title = stringResource(R.string.dynamic_color),
                    description = stringResource(R.string.dynamic_color_hint),
                    checked = state.dynamicColor,
                    onCheckedChange = { value ->
                        themeController.update { it.copy(dynamicColor = value) }
                    },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.theme_preset),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(R.string.theme_preset_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ThemePreset.entries.forEach { preset ->
                        ThemeSwatch(
                            preset = preset,
                            isDark = isDark,
                            selected = preset == state.preset && !state.dynamicColor,
                            enabled = !state.dynamicColor,
                            onClick = {
                                themeController.update { it.copy(preset = preset) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.dark_mode),
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        ButtonGroupDefaults.ConnectedSpaceBetween,
                    ),
                ) {
                    val modes = DarkModePreference.entries
                    modes.forEachIndexed { index, mode ->
                        val shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        ToggleButton(
                            checked = mode == state.darkMode,
                            onCheckedChange = { checked ->
                                if (checked) themeController.update { it.copy(darkMode = mode) }
                            },
                            shapes = shapes,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(
                                    when (mode) {
                                        DarkModePreference.SYSTEM -> R.string.dark_mode_system
                                        DarkModePreference.LIGHT -> R.string.dark_mode_light
                                        DarkModePreference.DARK -> R.string.dark_mode_dark
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeSwatch(
    preset: ThemePreset,
    isDark: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = preset.scheme(isDark)
    val alpha = if (enabled) 1f else 0.45f
    val description = stringResource(preset.nameRes)
    val polygon = when (preset) {
        ThemePreset.TANGERINE -> MaterialShapes.Cookie9Sided
        ThemePreset.FOREST -> MaterialShapes.Clover4Leaf
        ThemePreset.OCEAN -> MaterialShapes.Sunny
        ThemePreset.AMBER -> MaterialShapes.Cookie6Sided
    }
    val shape = polygon.toShape()
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            color = scheme.primary.copy(alpha = alpha),
            border = if (selected) {
                BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            },
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = description },
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
