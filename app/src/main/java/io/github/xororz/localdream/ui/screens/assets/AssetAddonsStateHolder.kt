package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.assets.EmbeddingArch
import io.github.xororz.localdream.data.assets.EmbeddingAssetItem
import io.github.xororz.localdream.data.assets.LoraAssetItem

/** Delete-confirmation targets for the embeddings and LoRA sections. */
@Immutable
data class AssetAddonsUiState(
    val embeddingToDelete: EmbeddingAssetItem? = null,
    val loraToDelete: LoraAssetItem? = null,
)

/** Unknown architectures stay hidden instead of showing an "UNKNOWN" badge. */
fun embeddingArchBadgeLabel(arch: EmbeddingArch): String? = arch.takeIf { it != EmbeddingArch.UNKNOWN }?.name

/** Dialog-only state for [AssetAddonsTab]; repository mutations stay in the tab. */
@Stable
class AssetAddonsStateHolder {
    var state by mutableStateOf(AssetAddonsUiState())
        private set

    fun requestEmbeddingDelete(item: EmbeddingAssetItem) {
        state = state.copy(embeddingToDelete = item)
    }

    fun dismissEmbeddingDelete() {
        state = state.copy(embeddingToDelete = null)
    }

    fun requestLoraDelete(item: LoraAssetItem) {
        state = state.copy(loraToDelete = item)
    }

    fun dismissLoraDelete() {
        state = state.copy(loraToDelete = null)
    }
}
