package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RunRootRulesTest {
    private fun model(
        id: String,
        name: String = id,
        ditKind: String = "",
        runOnCpu: Boolean = false,
        isSdxl: Boolean = false,
        isAnima: Boolean = false,
    ) = Model(
        id = id,
        name = name,
        description = "",
        baseUrl = "",
        ditKind = ditKind,
        runOnCpu = runOnCpu,
        isSdxl = isSdxl,
        isAnima = isAnima,
    )

    @Test
    fun referenceEditingSupport_onlyKleinAndQwen21() {
        assertTrue(supportsRunRootReferenceEditing("klein"))
        assertTrue(supportsRunRootReferenceEditing("qwen21"))
        assertFalse(supportsRunRootReferenceEditing("zimage"))
        assertFalse(supportsRunRootReferenceEditing("krea2turbo"))
        assertFalse(supportsRunRootReferenceEditing("KLEIN"))
        assertFalse(supportsRunRootReferenceEditing(""))
        assertFalse(supportsRunRootReferenceEditing(null))
    }

    @Test
    fun modelTraits_missingModelDisablesEveryCapability() {
        assertEquals(RunRootModelTraits(), runRootModelTraitsOf(null))
    }

    @Test
    fun modelTraits_mapsFixedCanvasCpuDitAndReferenceSupport() {
        val sdxl = runRootModelTraitsOf(model(id = "sdxl", isSdxl = true))
        assertTrue(sdxl.usesFixedCanvas)
        assertTrue(sdxl.isSdxl)
        assertFalse(sdxl.isDit)
        assertFalse(sdxl.runOnCpu)
        assertFalse(sdxl.supportsReferenceEditing)

        val anima = runRootModelTraitsOf(model(id = "anima", isAnima = true))
        assertTrue(anima.usesFixedCanvas)
        assertFalse(anima.isSdxl)
        assertFalse(anima.isDit)
        assertFalse(anima.supportsReferenceEditing)

        val klein = runRootModelTraitsOf(model(id = "klein", ditKind = "klein", runOnCpu = true))
        assertFalse(klein.usesFixedCanvas)
        assertTrue(klein.runOnCpu)
        assertTrue(klein.isDit)
        assertFalse(klein.isSdxl)
        assertTrue(klein.supportsReferenceEditing)

        val qwen = runRootModelTraitsOf(model(id = "qwen", ditKind = "qwen21"))
        assertTrue(qwen.isDit)
        assertTrue(qwen.supportsReferenceEditing)
        assertFalse(qwen.runOnCpu)

        val zimage = runRootModelTraitsOf(model(id = "zimage", ditKind = "zimage"))
        assertTrue(zimage.isDit)
        assertFalse(zimage.supportsReferenceEditing)
    }

    @Test
    fun resolveModel_remoteModeOnlyResolvesHostCatalogEntries() {
        val local = model(id = "m1", name = "Local One")
        val remote = model(id = "m1", name = "Remote One")
        val remoteOnly = model(id = "m2", name = "Remote Two")

        assertSame(
            remote,
            resolveRunRootModel(
                modelId = "m1",
                isRemote = true,
                localModels = listOf(local),
                remoteModels = listOf(remote, remoteOnly),
            ),
        )
        assertSame(
            remoteOnly,
            resolveRunRootModel(
                modelId = "m2",
                isRemote = true,
                localModels = listOf(local),
                remoteModels = listOf(remote, remoteOnly),
            ),
        )
        assertNull(
            resolveRunRootModel(
                modelId = "local-only",
                isRemote = true,
                localModels = listOf(model(id = "local-only")),
                remoteModels = listOf(remote),
            ),
        )
    }

    @Test
    fun resolveModel_localModeOnlyResolvesDeviceCatalogEntries() {
        val local = model(id = "m1", name = "Local One")
        val remote = model(id = "m1", name = "Remote One")

        assertSame(
            local,
            resolveRunRootModel(
                modelId = "m1",
                isRemote = false,
                localModels = listOf(local),
                remoteModels = listOf(remote),
            ),
        )
        assertNull(
            resolveRunRootModel(
                modelId = "remote-only",
                isRemote = false,
                localModels = listOf(local),
                remoteModels = listOf(model(id = "remote-only")),
            ),
        )
        assertNull(
            resolveRunRootModel(
                modelId = "missing",
                isRemote = false,
                localModels = listOf(local),
                remoteModels = listOf(remote),
            ),
        )
    }

    @Test
    fun backendHost_prefersRemoteGenerationHostAndFallsBackOnNullOrLocalMode() {
        val localHost = "localhost:8081"

        assertEquals("192.168.1.20:8081", resolveRunRootBackendHost("192.168.1.20:8081", localHost))
        assertEquals(localHost, resolveRunRootBackendHost(null, localHost))
    }

    @Test
    fun ultrafixGeometry_usesLongSideAsCanvasAnd512FloorForTile() {
        assertEquals(RunRootUltrafixGeometry(1536, 1536), resolveRunRootUltrafixGeometry(768, 1536))
        assertEquals(RunRootUltrafixGeometry(1536, 1536), resolveRunRootUltrafixGeometry(1536, 768))
        assertEquals(RunRootUltrafixGeometry(1024, 1024), resolveRunRootUltrafixGeometry(1024, 768))
        assertEquals(RunRootUltrafixGeometry(384, 512), resolveRunRootUltrafixGeometry(256, 384))
        assertEquals(RunRootUltrafixGeometry(512, 512), resolveRunRootUltrafixGeometry(512, 512))
        assertEquals(RunRootUltrafixGeometry(0, 512), resolveRunRootUltrafixGeometry(0, 0))
    }

    @Test
    fun historyDetailIdle_requiresIdleGenerationAndIdleResultActions() {
        for (isRunning in listOf(false, true)) {
            for (resultActionsIdle in listOf(false, true)) {
                assertEquals(
                    "isRunning=$isRunning resultActionsIdle=$resultActionsIdle",
                    !isRunning && resultActionsIdle,
                    isRunRootHistoryDetailIdle(
                        isRunning = isRunning,
                        resultActionsIdle = resultActionsIdle,
                    ),
                )
            }
        }
    }

    @Test
    fun remoteUpscalersOverride_remoteListsHostEntriesAndLocalSkipsProvider() {
        var localCalls = 0
        val localResult = runRootRemoteUpscalersOverride(isRemote = false) {
            localCalls += 1
            listOf("host-upscaler")
        }
        assertNull(localResult)
        assertEquals(0, localCalls)

        var remoteCalls = 0
        val remoteResult = runRootRemoteUpscalersOverride(isRemote = true) {
            remoteCalls += 1
            listOf("host-upscaler")
        }
        assertEquals(listOf("host-upscaler"), remoteResult)
        assertEquals(1, remoteCalls)
    }

    @Test
    fun remoteUpscalerPath_onlyResolvesHostWeightPathInRemoteMode() {
        val paths = mapOf("upscaler_anime" to "/host/weights/anime.pth")

        assertEquals(
            "/host/weights/anime.pth",
            runRootRemoteUpscalerPath(
                isRemote = true,
                remoteUpscalerPaths = paths,
                upscalerId = "upscaler_anime",
            ),
        )
        assertNull(
            runRootRemoteUpscalerPath(
                isRemote = false,
                remoteUpscalerPaths = paths,
                upscalerId = "upscaler_anime",
            ),
        )
        assertNull(
            runRootRemoteUpscalerPath(
                isRemote = true,
                remoteUpscalerPaths = paths,
                upscalerId = "missing",
            ),
        )
    }
}
