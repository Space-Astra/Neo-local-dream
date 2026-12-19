package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.runtime.Composable
import io.github.xororz.localdream.data.assets.ModelAssetItem
import io.github.xororz.localdream.ui.screens.DataBackupDialog
import io.github.xororz.localdream.ui.screens.ModelStorageMoveOverlay

@Composable
internal fun AssetsHomeDialogHost(
    showBackupDialog: Boolean,
    models: List<ModelAssetItem>,
    onDismissBackup: () -> Unit,
    onModelsChanged: () -> Unit,
) {
    if (showBackupDialog) {
        DataBackupDialog(
            installedModelIds = assetsHomeInstalledModelIds(models),
            onDismiss = onDismissBackup,
        )
    }

    ModelStorageMoveOverlay(onModelsChanged = onModelsChanged)
}
