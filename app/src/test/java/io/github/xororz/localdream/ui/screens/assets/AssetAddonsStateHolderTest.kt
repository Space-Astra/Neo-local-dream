package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.assets.EmbeddingArch
import io.github.xororz.localdream.data.assets.EmbeddingAssetItem
import io.github.xororz.localdream.data.assets.LoraAssetItem
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetAddonsStateHolderTest {
    private fun embedding(
        name: String,
        arch: EmbeddingArch = EmbeddingArch.SD15,
    ) = EmbeddingAssetItem(
        file = File("/tmp/$name.safetensors"),
        triggerWord = name,
        sizeBytes = 1024L,
        arch = arch,
    )

    private fun lora(name: String) = LoraAssetItem(
        file = File("/tmp/$name.safetensors"),
        displayName = name,
        sizeBytes = 2048L,
        lastModified = 1L,
    )

    @Test
    fun deleteTargets_openDismissAndStayIndependent() {
        val holder = AssetAddonsStateHolder()
        val embedding = embedding("artist")
        val lora = lora("style")
        assertNull(holder.state.embeddingToDelete)
        assertNull(holder.state.loraToDelete)

        holder.requestEmbeddingDelete(embedding)
        assertEquals(embedding, holder.state.embeddingToDelete)
        assertNull(holder.state.loraToDelete)

        holder.requestLoraDelete(lora)
        assertEquals(embedding, holder.state.embeddingToDelete)
        assertEquals(lora, holder.state.loraToDelete)

        holder.dismissEmbeddingDelete()
        assertNull(holder.state.embeddingToDelete)
        assertEquals(lora, holder.state.loraToDelete)

        holder.dismissLoraDelete()
        assertNull(holder.state.loraToDelete)
    }

    @Test
    fun deleteTargets_latestRequestReplacesPendingTarget() {
        val holder = AssetAddonsStateHolder()
        val firstEmbedding = embedding("first")
        val secondEmbedding = embedding("second")
        val firstLora = lora("first-lora")
        val secondLora = lora("second-lora")

        holder.requestEmbeddingDelete(firstEmbedding)
        holder.requestEmbeddingDelete(secondEmbedding)
        assertEquals(secondEmbedding, holder.state.embeddingToDelete)

        holder.requestLoraDelete(firstLora)
        holder.requestLoraDelete(secondLora)
        assertEquals(secondLora, holder.state.loraToDelete)
    }

    @Test
    fun embeddingArchBadgeLabel_hidesUnknownAndKeepsKnownNames() {
        assertEquals("SD15", embeddingArchBadgeLabel(EmbeddingArch.SD15))
        assertEquals("SDXL", embeddingArchBadgeLabel(EmbeddingArch.SDXL))
        assertNull(embeddingArchBadgeLabel(EmbeddingArch.UNKNOWN))
    }
}
