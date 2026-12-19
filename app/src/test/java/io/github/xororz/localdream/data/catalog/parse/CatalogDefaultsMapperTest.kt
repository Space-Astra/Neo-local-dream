package io.github.xororz.localdream.data.catalog.parse

import io.github.xororz.localdream.data.ModelConfig
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogDefaultsMapperTest {
    @Test
    fun missingOrNullDefaultsYieldEmptyConfig() {
        assertEquals(ModelConfig(), CatalogDefaultsMapper.parseDefaults(null))
        assertEquals(ModelConfig(), CatalogDefaultsMapper.parseDefaults(JSONObject()))
        val explicitNulls = JSONObject(
            """{"prompt":null,"negativePrompt":null,"steps":null,"cfg":null,"scheduler":null,"denoiseStrength":null}""",
        )
        assertEquals(ModelConfig(), CatalogDefaultsMapper.parseDefaults(explicitNulls))
    }

    @Test
    fun rawPromptsKeepWhitespaceAndIntentionalEmptyNegativePrompt() {
        val config = CatalogDefaultsMapper.parseDefaults(
            JSONObject("""{"prompt":"  a cat  ","negativePrompt":""}"""),
        )
        assertEquals("  a cat  ", config.prompt)
        assertEquals("", config.negativePrompt)
        assertNull(config.steps)
        assertNull(config.cfg)
        assertNull(config.scheduler)
        assertNull(config.denoiseStrength)
    }

    @Test
    fun numericDefaultsAreClampedAndInvalidSchedulerDropped() {
        val high = CatalogDefaultsMapper.parseDefaults(
            JSONObject("""{"steps":99,"cfg":0.1,"scheduler":"euler_karras","denoiseStrength":1.5}"""),
        )
        assertEquals(50f, high.steps)
        assertEquals(1f, high.cfg)
        assertEquals("euler_karras", high.scheduler)
        assertEquals(1f, high.denoiseStrength)

        val low = CatalogDefaultsMapper.parseDefaults(
            JSONObject("""{"steps":0.2,"cfg":55,"scheduler":"unknown","denoiseStrength":-0.3}"""),
        )
        assertEquals(1f, low.steps)
        assertEquals(30f, low.cfg)
        assertNull(low.scheduler)
        assertEquals(0f, low.denoiseStrength)

        val numericStrings = CatalogDefaultsMapper.parseDefaults(
            JSONObject("""{"steps":"12.5","cfg":"7.25","scheduler":" lcm ","denoiseStrength":"0.4"}"""),
        )
        assertEquals(12.5f, numericStrings.steps)
        assertEquals(7.25f, numericStrings.cfg)
        assertEquals("lcm", numericStrings.scheduler)
        assertEquals(0.4f, numericStrings.denoiseStrength)
    }
}
