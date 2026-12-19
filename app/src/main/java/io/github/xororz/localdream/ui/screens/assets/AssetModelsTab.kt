package io.github.xororz.localdream.ui.screens.assets

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.ModelAssetItem
import kotlinx.coroutines.launch

@Composable
internal fun AssetModelsTab(
    models: List<ModelAssetItem>,
    inventoryRepo: AssetInventoryRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detailTarget by remember { mutableStateOf<ModelAssetItem?>(null) }
    var deleteTarget by remember { mutableStateOf<ModelAssetItem?>(null) }

    val msgDeleted = stringResource(R.string.delete_success)
    val msgDeleteFailed = stringResource(R.string.delete_failed)
    val msgCacheCleared = stringResource(R.string.cache_cleared)

    if (models.isEmpty()) {
        ModelAssetEmptyState()
    } else {
        ModelAssetList(
            models = models,
            onOpenDetail = { detailTarget = it },
            onClearCache = { item ->
                scope.launch {
                    inventoryRepo.clearModelCache(item.id)
                    Toast.makeText(context, msgCacheCleared, Toast.LENGTH_SHORT).show()
                }
            },
            onDeleteRequest = { deleteTarget = it },
        )
    }

    detailTarget?.let { target ->
        ModelAssetDetailSheet(
            modelAsset = target,
            inventoryRepo = inventoryRepo,
            onDismiss = { detailTarget = null },
        )
    }

    deleteTarget?.let { target ->
        ModelAssetDeleteDialog(
            target = target,
            onDismiss = { deleteTarget = null },
            onConfirmDelete = { current, keepHistory ->
                deleteTarget = null
                scope.launch {
                    val ok = inventoryRepo.deleteModel(current, keepHistory = keepHistory)
                    Toast.makeText(
                        context,
                        if (ok) msgDeleted else msgDeleteFailed,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        )
    }
}
