package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.service.ModelDownloadService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelDownloadSessionTest {
    private val model = Model(id = "m1", name = "Model One", description = "", baseUrl = "")
    private val models = listOf(model)

    @Test
    fun reducer_progressActivatesModelAndBuildsBanner() {
        val state = reduceModelDownloadSession(
            ModelDownloadSessionState(),
            ModelDownloadEvent.Progress(
                modelId = "m1",
                modelName = "Model One",
                progress = 0.42f,
                downloadedBytes = 420L,
                totalBytes = 1000L,
            ),
        )

        assertTrue(state.isActive)
        val banner = state.toBannerState()!!
        assertEquals("m1", banner.modelId)
        assertEquals("Model One", banner.modelName)
        assertEquals(0.42f, banner.progress!!, 0f)
        assertEquals(420L, banner.downloadedBytes)
        assertEquals(1000L, banner.totalBytes)
    }

    @Test
    fun reducer_activatedClearsProgressAndBytes() {
        val downloading = ModelDownloadSessionState(
            activeModelId = "m1",
            activeModelName = "Model One",
            progress = 0.7f,
            downloadedBytes = 700L,
            totalBytes = 1000L,
        )
        val extracting = reduceModelDownloadSession(
            downloading,
            ModelDownloadEvent.Activated("m1", "Model One"),
        )

        assertTrue(extracting.isActive)
        assertNull(extracting.progress)
        assertEquals(0L, extracting.downloadedBytes)
        assertEquals(0L, extracting.totalBytes)
    }

    @Test
    fun reducer_completedClearsActiveModelButKeepsPendingError() {
        val state = ModelDownloadSessionState(
            activeModelId = "m1",
            activeModelName = "Model One",
            progress = 0.5f,
            downloadedBytes = 50L,
            totalBytes = 100L,
            errorMessage = "previous",
        )
        val completed = reduceModelDownloadSession(state, ModelDownloadEvent.Completed)

        assertFalse(completed.isActive)
        assertNull(completed.toBannerState())
        assertNull(completed.progress)
        assertEquals("previous", completed.errorMessage)
    }

    @Test
    fun reducer_failureClearsActiveDownloadAndStoresMessage() {
        val downloading = ModelDownloadSessionState(
            activeModelId = "m1",
            activeModelName = "Model One",
            progress = 0.3f,
            downloadedBytes = 30L,
            totalBytes = 100L,
        )
        val failed = reduceModelDownloadSession(
            downloading,
            ModelDownloadEvent.Failed("network lost"),
        )

        assertFalse(failed.isActive)
        assertNull(failed.progress)
        assertEquals("network lost", failed.errorMessage)
    }

    @Test
    fun reducer_idleClearsActiveDownloadOnlyWhenActive() {
        val inactive = ModelDownloadSessionState(errorMessage = "keep")
        assertEquals(inactive, reduceModelDownloadSession(inactive, ModelDownloadEvent.Idle))

        val downloading = ModelDownloadSessionState(
            activeModelId = "m1",
            activeModelName = "Model One",
            progress = 0.1f,
            downloadedBytes = 10L,
            totalBytes = 100L,
        )
        val idle = reduceModelDownloadSession(downloading, ModelDownloadEvent.Idle)
        assertFalse(idle.isActive)
        assertNull(idle.progress)
        assertEquals(0L, idle.downloadedBytes)
    }

    @Test
    fun reducer_errorDismissedIgnoresStaleMessage() {
        val failed = ModelDownloadSessionState(errorMessage = "newer")
        val staleDismiss = reduceModelDownloadSession(
            failed,
            ModelDownloadEvent.ErrorDismissed("older"),
        )
        assertEquals("newer", staleDismiss.errorMessage)

        val dismissed = reduceModelDownloadSession(
            failed,
            ModelDownloadEvent.ErrorDismissed("newer"),
        )
        assertNull(dismissed.errorMessage)
    }

    @Test
    fun holder_beginLocalShowsModelWithoutProgressAndDoesNotReplaceActive() {
        val holder = ModelDownloadSessionStateHolder()
        holder.beginLocal(model)
        assertEquals("m1", holder.state.activeModelId)
        assertEquals("Model One", holder.state.activeModelName)
        assertNull(holder.state.progress)

        val second = Model(id = "m2", name = "Model Two", description = "", baseUrl = "")
        holder.beginLocal(second)
        assertEquals("m1", holder.state.activeModelId)
    }

    @Test
    fun holder_collectsServiceStatesAndInvokesSuccessBeforeClearingCard() = runBlocking {
        val holder = ModelDownloadSessionStateHolder()

        holder.onServiceState(
            ModelDownloadService.DownloadState.Downloading(
                modelId = "m1",
                progress = 0.5f,
                downloadedBytes = 50L,
                totalBytes = 100L,
            ),
            models,
        )
        assertEquals(0.5f, holder.state.progress!!, 0f)
        assertEquals(50L, holder.state.downloadedBytes)

        holder.onServiceState(
            ModelDownloadService.DownloadState.Extracting("m1"),
            models,
        )
        assertEquals("m1", holder.state.activeModelId)
        assertNull(holder.state.progress)

        var refreshedId: String? = null
        var cardStillActive = false
        holder.onServiceState(
            ModelDownloadService.DownloadState.Success("m1"),
            models,
        ) { modelId ->
            refreshedId = modelId
            cardStillActive = holder.state.isActive
        }
        assertEquals("m1", refreshedId)
        assertTrue(cardStillActive)
        assertFalse(holder.state.isActive)
    }

    @Test
    fun holder_ignoresUnknownModelStatesAndSurfacesErrors() = runBlocking {
        val holder = ModelDownloadSessionStateHolder()

        holder.onServiceState(
            ModelDownloadService.DownloadState.Downloading(
                modelId = "unknown",
                progress = 0.5f,
                downloadedBytes = 50L,
                totalBytes = 100L,
            ),
            models,
        )
        holder.onServiceState(
            ModelDownloadService.DownloadState.Extracting("unknown"),
            models,
        )
        assertFalse(holder.state.isActive)

        holder.onServiceState(
            ModelDownloadService.DownloadState.Downloading(
                modelId = "m1",
                progress = 0.2f,
                downloadedBytes = 20L,
                totalBytes = 100L,
            ),
            models,
        )
        holder.onServiceState(
            ModelDownloadService.DownloadState.Error("m1", "network failed"),
            models,
        )
        assertFalse(holder.state.isActive)
        assertEquals("network failed", holder.state.errorMessage)

        holder.clearError("stale")
        assertEquals("network failed", holder.state.errorMessage)
        holder.clearError("network failed")
        assertNull(holder.state.errorMessage)
    }

    @Test
    fun holder_idleClearsActiveDownloadAfterServiceStops() = runBlocking {
        val holder = ModelDownloadSessionStateHolder()
        holder.beginLocal(model)
        holder.onServiceState(ModelDownloadService.DownloadState.Idle, models)
        assertFalse(holder.state.isActive)
        assertNull(holder.state.toBannerState())
    }
}
