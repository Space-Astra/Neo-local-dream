package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelListActionsStateHolderTest {
    private fun model(
        id: String,
        installed: Boolean = false,
        runOnCpu: Boolean = false,
        custom: Boolean = false,
        ditKind: String = "",
    ) = Model(
        id = id,
        name = id,
        description = "",
        baseUrl = "",
        isDownloaded = installed,
        runOnCpu = runOnCpu,
        isCustom = custom,
        ditKind = ditKind,
    )

    @Test
    fun deriveModelListBuckets_partitionsByBackendAndPinsFirstWithinEachTab() {
        val models = listOf(
            model("cpu_second", runOnCpu = true),
            model("npu_first"),
            model("dit_zimage", ditKind = "zimage", runOnCpu = true),
            model("npu_second"),
            model("cpu_first", runOnCpu = true),
            model("dit_klein", ditKind = "klein"),
        )

        val buckets = deriveModelListBuckets(
            models,
            pinnedIds = listOf("npu_second", "cpu_first", "missing_id"),
        )

        assertEquals(listOf("cpu_first", "cpu_second"), buckets.modelsForPage(0).map { it.id })
        assertEquals(listOf("npu_second", "npu_first"), buckets.modelsForPage(1).map { it.id })
        // DiT models belong to the DiT tab only, even when runOnCpu is set.
        assertEquals(listOf("dit_zimage", "dit_klein"), buckets.modelsForPage(2).map { it.id })
        // Unknown pages fall back to the DiT bucket like the screen's when(page).
        assertEquals(buckets.ditModels, buckets.modelsForPage(3))
    }

    @Test
    fun coerceInitialModelPage_clampsSavedPageAndHandlesEmptyPager() {
        assertEquals(0, coerceInitialModelPage(0, 3))
        assertEquals(2, coerceInitialModelPage(2, 3))
        assertEquals(2, coerceInitialModelPage(99, 3))
        assertEquals(0, coerceInitialModelPage(-4, 3))
        assertEquals(0, coerceInitialModelPage(5, 0))
        assertEquals(0, coerceInitialModelPage(5, -1))
    }

    @Test
    fun resolveModelCardClick_remoteModeWinsOverLocalDeviceChecks() {
        val unsupportedNpu = model("npu_new")

        assertEquals(
            ModelCardClickAction.NAVIGATE_REMOTE,
            resolveModelCardClick(
                model = unsupportedNpu,
                remoteActive = true,
                remoteOnline = true,
                deviceSupported = false,
                isSelectionMode = true,
            ),
        )
        assertEquals(
            ModelCardClickAction.SHOW_REMOTE_OFFLINE,
            resolveModelCardClick(
                model = unsupportedNpu.copy(isDownloaded = true),
                remoteActive = true,
                remoteOnline = false,
                deviceSupported = true,
                isSelectionMode = false,
            ),
        )
    }

    @Test
    fun resolveModelCardClick_blocksUnsupportedNpuOnlyForBuiltInNpuModels() {
        val builtInNpu = model("npu_new")
        val cpu = model("cpu_model", runOnCpu = true)
        val custom = model("custom_model", custom = true)

        assertEquals(
            ModelCardClickAction.SHOW_UNSUPPORTED_NPU,
            resolveModelCardClick(
                model = builtInNpu,
                remoteActive = false,
                remoteOnline = false,
                deviceSupported = false,
                isSelectionMode = false,
            ),
        )
        // Device-support check still precedes selection mode, matching the screen.
        assertEquals(
            ModelCardClickAction.SHOW_UNSUPPORTED_NPU,
            resolveModelCardClick(
                model = builtInNpu.copy(isDownloaded = true),
                remoteActive = false,
                remoteOnline = false,
                deviceSupported = false,
                isSelectionMode = true,
            ),
        )
        assertEquals(
            ModelCardClickAction.REQUEST_DOWNLOAD,
            resolveModelCardClick(
                model = cpu,
                remoteActive = false,
                remoteOnline = false,
                deviceSupported = false,
                isSelectionMode = false,
            ),
        )
        assertEquals(
            ModelCardClickAction.REQUEST_DOWNLOAD,
            resolveModelCardClick(
                model = custom,
                remoteActive = false,
                remoteOnline = false,
                deviceSupported = false,
                isSelectionMode = false,
            ),
        )
        assertEquals(
            ModelCardClickAction.REQUEST_DOWNLOAD,
            resolveModelCardClick(
                model = builtInNpu,
                remoteActive = false,
                remoteOnline = false,
                deviceSupported = true,
                isSelectionMode = false,
            ),
        )
    }

    @Test
    fun resolveModelCardClick_routesLocalSelectionDownloadAndRun() {
        val downloadable = model("downloadable")
        val installed = model("installed", installed = true)

        assertEquals(
            ModelCardClickAction.REQUEST_DOWNLOAD,
            resolveModelCardClick(
                model = downloadable,
                remoteActive = false,
                remoteOnline = false,
                deviceSupported = true,
                isSelectionMode = false,
            ),
        )
        assertEquals(
            ModelCardClickAction.NAVIGATE_LOCAL,
            resolveModelCardClick(
                model = installed,
                remoteActive = false,
                remoteOnline = false,
                deviceSupported = true,
                isSelectionMode = false,
            ),
        )
        assertEquals(
            ModelCardClickAction.TOGGLE_SELECTION,
            resolveModelCardClick(
                model = installed,
                remoteActive = false,
                remoteOnline = false,
                deviceSupported = true,
                isSelectionMode = true,
            ),
        )
    }

    @Test
    fun shouldEnterSelection_requiresInstalledLocalModelOutsideSelectionMode() {
        val installed = model("installed", installed = true)

        assertTrue(shouldEnterSelection(installed, remoteActive = false, isSelectionMode = false))
        assertFalse(
            shouldEnterSelection(
                installed.copy(isDownloaded = false),
                remoteActive = false,
                isSelectionMode = false,
            ),
        )
        assertFalse(shouldEnterSelection(installed, remoteActive = true, isSelectionMode = false))
        assertFalse(shouldEnterSelection(installed, remoteActive = false, isSelectionMode = true))
    }

    @Test
    fun actionsHolder_tracksPendingDownloadConfirmation() {
        val holder = ModelListActionsStateHolder()
        val first = model("first")
        val second = model("second")

        assertNull(holder.downloadConfirmModel)
        assertNull(holder.consumeDownloadConfirm())

        holder.requestDownloadConfirm(first)
        assertEquals(first, holder.downloadConfirmModel)
        holder.requestDownloadConfirm(second)
        assertEquals(second, holder.downloadConfirmModel)

        assertEquals(second, holder.consumeDownloadConfirm())
        assertNull(holder.downloadConfirmModel)

        holder.requestDownloadConfirm(first)
        holder.dismissDownloadConfirm()
        assertNull(holder.downloadConfirmModel)
        assertNull(holder.consumeDownloadConfirm())
    }
}
