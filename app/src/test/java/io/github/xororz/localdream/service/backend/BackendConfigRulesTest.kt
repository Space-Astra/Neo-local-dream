package io.github.xororz.localdream.service.backend

import io.github.xororz.localdream.data.DitResolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendConfigRulesTest {
    @Test
    fun ditBackendTypesMatchDownloadableEngineSet() {
        listOf("zimage", "klein", "qwen21", "krea2turbo").forEach { backendType ->
            assertTrue(backendType, BackendConfigRules.isDitBackend(backendType))
        }
        listOf("sd15cpu", "sd15npu", "sdxl", "sdxlmnn", "anima", "upscaler", "").forEach { backendType ->
            assertFalse(backendType, BackendConfigRules.isDitBackend(backendType))
        }
    }

    @Test
    fun ditConfigsSnapAndClampBothDimensions() {
        val config = BackendConfigRules.create(
            modelId = "zimage",
            backendType = "zimage",
            requestedWidth = 1000,
            requestedHeight = 1500,
            listenOnAll = true,
        )
        assertEquals(DitResolution.snap(1000), config.width)
        assertEquals(DitResolution.snap(1500), config.height)
        assertEquals(1024, config.width)
        assertEquals(1472, config.height)
        assertEquals("zimage", config.modelId)
        assertEquals("zimage", config.backendType)
        assertTrue(config.listenOnAll)

        val clampedLow = BackendConfigRules.create("m", "klein", 100, 100, false)
        assertEquals(DitResolution.MIN_SIZE, clampedLow.width)
        assertEquals(DitResolution.MIN_SIZE, clampedLow.height)

        val clampedHigh = BackendConfigRules.create("m", "qwen21", 9999, 4096, false)
        assertEquals(DitResolution.MAX_SIZE, clampedHigh.width)
        assertEquals(DitResolution.MAX_SIZE, clampedHigh.height)
    }

    @Test
    fun nonDitConfigsKeepRequestedResolutionVerbatim() {
        val config = BackendConfigRules.create(
            modelId = "sd15",
            backendType = "sd15npu",
            requestedWidth = 333,
            requestedHeight = 777,
            listenOnAll = false,
        )
        assertEquals(333, config.width)
        assertEquals(777, config.height)
        assertEquals("sd15", config.modelId)
        assertEquals("sd15npu", config.backendType)
        assertFalse(config.listenOnAll)
    }

    @Test
    fun upscalerBackendTypeConstantIsStable() {
        assertEquals("upscaler", BackendConfigRules.UPSCALER_BACKEND_TYPE)
    }
}
