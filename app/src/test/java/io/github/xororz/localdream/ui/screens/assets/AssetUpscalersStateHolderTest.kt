package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.data.assets.UpscalerAssetItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetUpscalersStateHolderTest {
    private fun assetItem(id: String) = UpscalerAssetItem(
        upscaler = UpscalerModel(
            id = id,
            name = "Upscaler $id",
            description = "desc",
            baseUrl = "",
            fileUri = "",
        ),
        sizeBytes = 1024L,
        backendLabel = "MNN",
    )

    @Test
    fun deleteTarget_startsNull() {
        val holder = AssetUpscalersStateHolder()
        assertNull(holder.deleteTarget)
    }

    @Test
    fun requestDelete_setsTargetAndDismissClearsIt() {
        val holder = AssetUpscalersStateHolder()
        val target = assetItem("anime")

        holder.requestDelete(target)
        assertEquals(target, holder.deleteTarget)

        holder.dismissDelete()
        assertNull(holder.deleteTarget)
    }

    @Test
    fun requestDelete_latestTargetReplacesPendingAndDismissIsIdempotent() {
        val holder = AssetUpscalersStateHolder()
        val first = assetItem("first")
        val second = assetItem("second")

        holder.requestDelete(first)
        holder.requestDelete(second)
        assertEquals(second, holder.deleteTarget)

        holder.dismissDelete()
        holder.dismissDelete()
        assertNull(holder.deleteTarget)

        holder.requestDelete(first)
        assertEquals(first, holder.deleteTarget)
    }
}
