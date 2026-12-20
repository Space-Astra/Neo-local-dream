package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.Model
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelListHomeCardClickHandlerTest {
    private fun model(
        id: String,
        installed: Boolean = true,
    ) = Model(
        id = id,
        name = id,
        description = "",
        baseUrl = "",
        isDownloaded = installed,
    )

    private fun handler(
        events: MutableList<String>,
        deviceSupported: Boolean = true,
    ) = ModelListHomeCardClickHandler(
        localDeviceSupported = {
            events += "deviceCheck"
            deviceSupported
        },
        navigateRemote = { id -> events += "navigateRemote:$id" },
        navigateLocal = { id -> events += "navigateLocal:$id" },
        showRemoteOffline = { events += "remoteOffline" },
        showUnsupportedNpu = { events += "unsupportedNpu" },
        toggleSelection = { selected -> events += "toggle:${selected.id}" },
        requestDownload = { selected -> events += "download:${selected.id}" },
    )

    @Test
    fun remoteOnlineNavigatesRemotelyWithoutLocalSupportCheck() {
        val events = mutableListOf<String>()
        handler(events, deviceSupported = false).onClick(
            model = model("remote_model", installed = false),
            remoteActive = true,
            remoteOnline = true,
            isSelectionMode = true,
        )

        assertEquals(listOf("navigateRemote:remote_model"), events)
    }

    @Test
    fun remoteOfflineShowsOfflineMessageWithoutLocalSupportCheck() {
        val events = mutableListOf<String>()
        handler(events).onClick(
            model = model("remote_model"),
            remoteActive = true,
            remoteOnline = false,
            isSelectionMode = false,
        )

        assertEquals(listOf("remoteOffline"), events)
    }

    @Test
    fun unsupportedLocalNpuWinsOverSelectionMode() {
        val events = mutableListOf<String>()
        handler(events, deviceSupported = false).onClick(
            model = model("npu_model"),
            remoteActive = false,
            remoteOnline = false,
            isSelectionMode = true,
        )

        assertEquals(listOf("deviceCheck", "unsupportedNpu"), events)
    }

    @Test
    fun installedModelInSelectionModeTogglesSelection() {
        val events = mutableListOf<String>()
        handler(events).onClick(
            model = model("installed"),
            remoteActive = false,
            remoteOnline = false,
            isSelectionMode = true,
        )

        assertEquals(listOf("deviceCheck", "toggle:installed"), events)
    }

    @Test
    fun supportedMissingModelRequestsDownload() {
        val events = mutableListOf<String>()
        handler(events, deviceSupported = true).onClick(
            model = model("downloadable", installed = false),
            remoteActive = false,
            remoteOnline = false,
            isSelectionMode = false,
        )

        assertEquals(listOf("deviceCheck", "download:downloadable"), events)
    }

    @Test
    fun installedLocalModelNavigatesLocally() {
        val events = mutableListOf<String>()
        handler(events).onClick(
            model = model("installed"),
            remoteActive = false,
            remoteOnline = false,
            isSelectionMode = false,
        )

        assertEquals(listOf("deviceCheck", "navigateLocal:installed"), events)
    }
}
