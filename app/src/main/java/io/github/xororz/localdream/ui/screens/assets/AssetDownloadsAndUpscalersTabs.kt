package io.github.xororz.localdream.ui.screens.assets

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.UpscalerAssetItem
import io.github.xororz.localdream.service.ModelDownloadService
import kotlinx.coroutines.launch

@Composable
internal fun AssetDownloadsTab(
    downloadState: ModelDownloadService.DownloadState,
    onBrowseModels: () -> Unit,
) {
    val context = LocalContext.current
    val queue by ModelDownloadService.queueState.collectAsState()
    val uiState = buildAssetDownloadsUiState(queue = queue, downloadState = downloadState)

    fun dispatchDownloadAction(action: String, modelId: String? = null) {
        val intent = Intent(context, ModelDownloadService::class.java).apply {
            this.action = action
            if (modelId != null) putExtra(ModelDownloadService.EXTRA_MODEL_ID, modelId)
        }
        context.startService(intent)
    }

    AssetDownloadsTabContent(
        uiState = uiState,
        onBrowseModels = onBrowseModels,
        onDownloadAction = { action, modelId -> dispatchDownloadAction(action, modelId) },
    )
}

@Composable
internal fun AssetUpscalersTab(
    upscalers: List<UpscalerAssetItem>,
    downloadState: ModelDownloadService.DownloadState,
    inventoryRepo: AssetInventoryRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState = remember { AssetUpscalersStateHolder() }

    val msgImportSuccess = stringResource(R.string.assets_upscalers_import_success)
    val msgImportFailed = stringResource(R.string.assets_upscalers_import_failed)
    val msgDeleted = stringResource(R.string.delete_success)
    val msgUnknown = stringResource(R.string.unknown_error)

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = inventoryRepo.importCustomUpscaler(uri)
            result.onSuccess { model ->
                Toast.makeText(
                    context,
                    msgImportSuccess.format(model.name),
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    msgImportFailed.format(err.message ?: msgUnknown),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    AssetUpscalersTabContent(
        upscalers = upscalers,
        downloadState = downloadState,
        onImportClick = { importLauncher.launch("*/*") },
        onStartDownload = { upscaler -> upscaler.startDownload(context) },
        deleteTarget = uiState.deleteTarget,
        onDeleteRequest = uiState::requestDelete,
        onConfirmDelete = { target ->
            uiState.dismissDelete()
            scope.launch {
                if (inventoryRepo.deleteUpscaler(target.upscaler.id)) {
                    Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                }
            }
        },
        onDismissDelete = uiState::dismissDelete,
    )
}
