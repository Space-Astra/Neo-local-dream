package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.assets.UpscalerAssetItem

/** Tracks which upscaler the delete-confirmation dialog is targeting. */
@Stable
class AssetUpscalersStateHolder {
    var deleteTarget by mutableStateOf<UpscalerAssetItem?>(null)
        private set

    fun requestDelete(item: UpscalerAssetItem) {
        deleteTarget = item
    }

    fun dismissDelete() {
        deleteTarget = null
    }
}
