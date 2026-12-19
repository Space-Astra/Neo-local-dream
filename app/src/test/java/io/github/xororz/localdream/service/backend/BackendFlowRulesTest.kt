package io.github.xororz.localdream.service.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackendFlowRulesTest {
    @Test
    fun intentAndPreferenceContractConstantsStayStable() {
        assertEquals("modelId", BackendFlowRules.EXTRA_MODEL_ID)
        assertEquals("backendType", BackendFlowRules.EXTRA_BACKEND_TYPE)
        assertEquals("width", BackendFlowRules.EXTRA_WIDTH)
        assertEquals("height", BackendFlowRules.EXTRA_HEIGHT)
        assertEquals(512, BackendFlowRules.DEFAULT_WIDTH)
        assertEquals(512, BackendFlowRules.DEFAULT_HEIGHT)
        assertEquals("app_prefs", BackendFlowRules.PREFS_NAME)
        assertEquals("listen_on_all_addresses", BackendFlowRules.PREF_LISTEN_ON_ALL)
    }

    @Test
    fun missingRequiredExtrasYieldNullConfigWithoutWarning() {
        assertNull(BackendFlowRules.parseStartConfig(null, "sd15npu", 512, 512, false).config)
        assertNull(BackendFlowRules.parseStartConfig("model-a", null, 512, 512, false).config)
        assertNull(BackendFlowRules.parseStartConfig(null, null, 512, 512, true).config)
        assertNull(BackendFlowRules.parseStartConfig(null, "sd15npu", 512, 512, false).warning)
    }

    @Test
    fun validExtrasCreateConfigAndWarnOnlyWhenDitResolutionSnaps() {
        val snapped = BackendFlowRules.parseStartConfig(
            modelId = "zimage",
            backendType = "zimage",
            requestedWidth = 1000,
            requestedHeight = 1500,
            listenOnAll = true,
        )
        assertEquals(
            BackendConfig(
                modelId = "zimage",
                backendType = "zimage",
                width = 1024,
                height = 1472,
                listenOnAll = true,
            ),
            snapped.config,
        )
        assertEquals("unsupported DiT resolution 1000x1500; using 1024x1472", snapped.warning)

        val exact = BackendFlowRules.parseStartConfig(
            modelId = "sd15",
            backendType = "sd15npu",
            requestedWidth = 333,
            requestedHeight = 777,
            listenOnAll = false,
        )
        assertEquals(
            BackendConfig(
                modelId = "sd15",
                backendType = "sd15npu",
                width = 333,
                height = 777,
                listenOnAll = false,
            ),
            exact.config,
        )
        assertNull(exact.warning)

        val ditExact = BackendFlowRules.parseStartConfig("klein", "klein", 1024, 1024, false)
        assertNotNull(ditExact.config)
        assertNull(ditExact.warning)
    }
}
