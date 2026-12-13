package io.github.xororz.localdream.data

import io.github.xororz.localdream.ui.screens.hasAdvancedFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryFilterAndConfigTest {
    @Test
    fun hasAdvancedFiltersRespectsIncludeModelIdsFlag() {
        val modelOnlyFilter = HistoryFilter(modelIds = setOf("z_image_turbo"))
        assertFalse(modelOnlyFilter.hasAdvancedFilters(includeModelIds = false))
        assertTrue(modelOnlyFilter.hasAdvancedFilters(includeModelIds = true))

        val emptyFilter = HistoryFilter()
        assertFalse(emptyFilter.hasAdvancedFilters(includeModelIds = true))

        val ascendingFilter = HistoryFilter(descending = false)
        assertTrue(ascendingFilter.hasAdvancedFilters(includeModelIds = false))
    }

    @Test
    fun toSqlQueryExpandsTxt2ImgToIncludeUnknownAndFormatsOrder() {
        val filter = HistoryFilter(
            modelIds = setOf("flux2_klein_4b"),
            modes = setOf(GenerationMode.TXT2IMG),
            devices = setOf(DeviceFilter.NPU, DeviceFilter.GPU),
            favorites = setOf(FavoriteFilter.FAVORITE),
            promptSubstring = "cat",
            descending = false,
        )
        val query = filter.toSqlQuery()
        assertTrue(query.sql.contains("modelId IN (?)"))
        assertTrue(query.sql.contains("mode IN (?,?)"))
        assertTrue(query.sql.contains("runOnCpu = 0"))
        assertTrue(query.sql.contains("(runOnCpu = 1 AND useOpenCL = 1)"))
        assertTrue(query.sql.contains("favorite = 1"))
        assertTrue(query.sql.contains("ORDER BY timestamp ASC, id ASC"))
    }

    @Test
    fun modelConfigMergePriorityPrefersCodeThenConfigThenGlobal() {
        val code = ModelConfig(steps = 8f, cfg = 1f)
        val json = ModelConfig(steps = 20f, scheduler = "euler", prompt = "custom prompt")

        val resolved = code.withFallback(json).resolve()
        assertEquals(8f, resolved.steps)
        assertEquals(1f, resolved.cfg)
        assertEquals("euler", resolved.scheduler)
        assertEquals("custom prompt", resolved.prompt)
        assertEquals(GenerationDefaults.GLOBAL.denoiseStrength, resolved.denoiseStrength)
    }
}
