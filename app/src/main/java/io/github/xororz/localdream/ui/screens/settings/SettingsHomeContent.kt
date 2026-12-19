package io.github.xororz.localdream.ui.screens.settings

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState
import io.github.xororz.localdream.data.catalog.CatalogSyncStatus
import io.github.xororz.localdream.ui.screens.ModelStorageMoveOverlay
import io.github.xororz.localdream.ui.screens.ModelStorageSection

/** Settings home layout: top bar, section list and dialog/overlay hosts. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsHomeContent(
    state: SettingsHomeStateHolder,
    featureState: SettingsFeatureStateHolder,
    dictionaryState: DictionaryState,
    catalogSyncStatus: CatalogSyncStatus,
    showUpscaleEntry: Boolean,
    includeModelStorage: Boolean,
    installedModelIds: () -> Set<String>,
    onOpenUpscale: () -> Unit,
    onOpenRemoteLink: () -> Unit,
    onOpenAssets: () -> Unit,
    onCustomBaseUrlFocusLost: () -> Unit,
    onSourceSelected: (DownloadSourceOption) -> Unit,
    onSyncCatalog: () -> Unit,
    onClearCatalog: () -> Unit,
    onSaveHfToken: () -> Unit,
    onClearHfToken: () -> Unit,
    onImportMainCsv: () -> Unit,
    onImportTranslationCsv: () -> Unit,
    onClearMainCsv: () -> Unit,
    onClearTranslationCsv: () -> Unit,
    onCleanTemp: () -> Unit,
    onConfirmCleanTemp: () -> Unit,
    onModelsChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                        onOpenUpscale = onOpenUpscale,
                        onOpenRemoteLink = onOpenRemoteLink,
                        onOpenAssets = onOpenAssets,
                    )
                }

                item(key = "download_source_section") {
                    DownloadSourceSection(
                        selectedSource = state.selectedSource,
                        customBaseUrl = state.tempBaseUrl,
                        onCustomBaseUrlChange = state::onCustomBaseUrlChange,
                        onCustomBaseUrlFocusLost = onCustomBaseUrlFocusLost,
                        onSourceSelected = onSourceSelected,
                    )
                }

                item(key = "remote_catalog_section") {
                    RemoteCatalogSection(
                        remoteCatalogUrlInput = state.remoteCatalogUrlInput,
                        onRemoteCatalogUrlInputChange = state::onRemoteCatalogUrlInputChange,
                        catalogSyncing = state.catalogSyncing,
                        catalogSyncStatus = catalogSyncStatus,
                        hfTokenInput = state.hfTokenInput,
                        onHfTokenInputChange = state::onHfTokenInputChange,
                        onSyncCatalog = onSyncCatalog,
                        onClearCatalog = onClearCatalog,
                        onSaveHfToken = onSaveHfToken,
                        onClearHfToken = onClearHfToken,
                    )
                }

                if (includeModelStorage) {
                    item(key = "model_storage_section") { ModelStorageSection() }
                }

                item(key = "appearance_section") { AppearanceSection() }

                item(key = "feature_settings_section") {
                    FeatureSettingsSection(
                        featureState = featureState,
                        dictionaryState = dictionaryState,
                        tagImportInProgress = state.tagImportInProgress,
                        onImportMainCsv = onImportMainCsv,
                        onImportTranslationCsv = onImportTranslationCsv,
                        onClearMainCsv = onClearMainCsv,
                        onClearTranslationCsv = onClearTranslationCsv,
                    )
                }

                item(key = "maintenance_cards") {
                    MaintenanceSection(
                        onOpenBackup = state::requestBackupDialog,
                        onCleanTemp = onCleanTemp,
                        onOpenHelp = state::requestHelpDialog,
                    )
                }
            }
        }

        SettingsDialogHost(
            showBackupDialog = state.showBackupDialog,
            onDismissBackup = state::dismissBackupDialog,
            installedModelIds = installedModelIds,
            showCleanTempDialog = state.showCleanTempDialog,
            tempScanBytes = state.tempScanBytes,
            onDismissCleanTemp = state::dismissCleanTempDialog,
            onConfirmCleanTemp = onConfirmCleanTemp,
            showHelpDialog = state.showHelpDialog,
            onDismissHelp = state::dismissHelpDialog,
        )

        ModelStorageMoveOverlay(onModelsChanged = onModelsChanged)
    }
}
