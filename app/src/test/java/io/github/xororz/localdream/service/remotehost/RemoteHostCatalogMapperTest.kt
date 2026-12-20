package io.github.xororz.localdream.service.remotehost

import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelConfig
import io.github.xororz.localdream.remote.RemoteModelDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteHostCatalogMapperTest {
    private fun model(
        id: String = "model",
        runOnCpu: Boolean = false,
        isSdxl: Boolean = false,
        isAnima: Boolean = false,
        ditKind: String = "",
        isCustom: Boolean = false,
        generationSize: Int = 512,
        codeDefaults: ModelConfig = ModelConfig(),
    ) = Model(
        id = id,
        name = "Pretty Model",
        description = "A test model",
        baseUrl = "",
        isDownloaded = true,
        codeDefaults = codeDefaults,
        runOnCpu = runOnCpu,
        isCustom = isCustom,
        isSdxl = isSdxl,
        isAnima = isAnima,
        ditKind = ditKind,
        generationSize = generationSize,
    )

    @Test
    fun mapsMetadataResolvedDefaultsAndResolutions() {
        val source = model(
            id = "sd15_custom",
            isCustom = true,
            generationSize = 768,
            codeDefaults = ModelConfig(
                prompt = "sunset",
                negativePrompt = "blur",
                steps = 28f,
                cfg = 6.5f,
                scheduler = "euler",
            ),
        )

        val info = RemoteHostCatalogMapper.toRemoteInfo(source) { listOf(768 to 1024) }

        assertEquals("sd15_custom", info.id)
        assertEquals("Pretty Model", info.name)
        assertEquals("A test model", info.description)
        assertFalse(info.runOnCpu)
        assertFalse(info.isSdxl)
        assertFalse(info.isAnima)
        assertEquals("", info.ditKind)
        assertTrue(info.isCustom)
        assertEquals(768, info.generationSize)
        assertEquals(RemoteModelDefaults("sunset", "blur", 28f, 6.5f, "euler"), info.defaults)
        assertEquals(listOf(512 to 512, 768 to 1024), info.resolutions)
    }

    @Test
    fun fallsBackToGlobalDefaultsWhenModelConfigOmitsFields() {
        val info = RemoteHostCatalogMapper.toRemoteInfo(model()) { emptyList() }

        assertEquals(
            RemoteModelDefaults(
                prompt = "",
                negativePrompt = "",
                steps = 20f,
                cfg = 7f,
                scheduler = "dpm",
            ),
            info.defaults,
        )
    }

    @Test
    fun ditModelKeepsKindAndSkipsPatchScan() {
        val source = model(ditKind = "zimage", generationSize = 1024)
        var scans = 0

        val info = RemoteHostCatalogMapper.toRemoteInfo(source) {
            scans += 1
            listOf(768 to 768)
        }

        assertEquals("zimage", info.ditKind)
        assertEquals(1024, info.generationSize)
        assertTrue(info.resolutions.isEmpty())
        assertEquals(0, scans)
        assertFalse(RemoteHostCatalogMapper.needsPatchScan(source))
    }

    @Test
    fun patchScanOnlyRunsForFreeCanvasNonCpuModels() {
        val ineligible = listOf(
            model(runOnCpu = true),
            model(isSdxl = true),
            model(isAnima = true),
            model(ditKind = "klein"),
            model(runOnCpu = true, isSdxl = true, isAnima = true, ditKind = "zimage"),
        )
        for (source in ineligible) {
            var scans = 0
            val info = RemoteHostCatalogMapper.toRemoteInfo(source) {
                scans += 1
                listOf(768 to 768)
            }
            assertTrue(info.resolutions.isEmpty())
            assertEquals(0, scans)
            assertFalse(RemoteHostCatalogMapper.needsPatchScan(source))
        }

        val eligible = model()
        var scans = 0
        val info = RemoteHostCatalogMapper.toRemoteInfo(eligible) {
            scans += 1
            listOf(768 to 768)
        }
        assertTrue(RemoteHostCatalogMapper.needsPatchScan(eligible))
        assertEquals(1, scans)
        assertEquals(listOf(512 to 512, 768 to 768), info.resolutions)
    }

    @Test
    fun eligibleModelPrepends512AndDeduplicatesPatchResolutions() {
        val patches = listOf(
            768 to 1024,
            512 to 512,
            768 to 1024,
            512 to 768,
        )

        val info = RemoteHostCatalogMapper.toRemoteInfo(model()) { patches }

        assertEquals(
            listOf(512 to 512, 768 to 1024, 512 to 768),
            info.resolutions,
        )
    }
}
