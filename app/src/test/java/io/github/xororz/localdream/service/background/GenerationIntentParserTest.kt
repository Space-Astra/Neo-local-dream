package io.github.xororz.localdream.service.background

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationIntentParserTest {
    private class FakeIntentReader(
        private val strings: Map<String, String?> = emptyMap(),
        private val ints: Map<String, Int> = emptyMap(),
        private val floats: Map<String, Float> = emptyMap(),
        private val longs: Map<String, Long> = emptyMap(),
        private val booleans: Map<String, Boolean> = emptyMap(),
        private val extraKeys: Set<String> = emptySet(),
    ) : GenerationIntentReader {
        override fun getStringExtra(key: String): String? = strings[key]

        override fun getIntExtra(key: String, defaultValue: Int): Int = ints[key] ?: defaultValue

        override fun getFloatExtra(key: String, defaultValue: Float): Float = floats[key] ?: defaultValue

        override fun getLongExtra(key: String, defaultValue: Long): Long = longs[key] ?: defaultValue

        override fun getBooleanExtra(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue

        override fun hasExtra(key: String): Boolean = key in extraKeys ||
            key in strings ||
            key in ints ||
            key in floats ||
            key in longs ||
            key in booleans
    }

    @Test
    fun parseActionOnlyTreatsExactStopActionAsStop() {
        assertEquals(
            GenerationIntentAction.STOP,
            GenerationIntentParser.parseAction("stop_generation", "stop_generation"),
        )
        assertEquals(
            GenerationIntentAction.START,
            GenerationIntentParser.parseAction("stop_generation ", "stop_generation"),
        )
        assertEquals(GenerationIntentAction.START, GenerationIntentParser.parseAction("START", "stop_generation"))
        assertEquals(GenerationIntentAction.START, GenerationIntentParser.parseAction("", "stop_generation"))
        assertEquals(GenerationIntentAction.START, GenerationIntentParser.parseAction(null, "stop_generation"))
        assertEquals(GenerationIntentAction.STOP, GenerationIntentParser.parseAction("halt", "halt"))
    }

    @Test
    fun parseRequestAppliesDefaultsWhenExtrasMissing() {
        val request = GenerationIntentParser.parseRequest("a cat", FakeIntentReader(), "localhost:8081")

        assertEquals("a cat", request.prompt)
        assertEquals("", request.negativePrompt)
        assertEquals(28, request.steps)
        assertEquals(7f, request.cfg)
        assertNull(request.seed)
        assertEquals(512, request.width)
        assertEquals(512, request.height)
        assertEquals(512, request.effectiveWidth)
        assertEquals(512, request.effectiveHeight)
        assertEquals(0.6f, request.denoiseStrength)
        assertFalse(request.useOpenCl)
        assertEquals("dpm", request.scheduler)
        assertEquals("1:1", request.aspectRatio)
        assertFalse(request.ultrafix)
        assertEquals(512, request.ultrafixTileSize)
        assertEquals("localhost:8081", request.backendHost)
        assertFalse(request.hasImage)
        assertFalse(request.hasMask)
        assertFalse(request.hasReferenceImages)
    }

    @Test
    fun parseRequestMapsEveryExplicitExtra() {
        val reader = FakeIntentReader(
            strings = mapOf(
                "negative_prompt" to "blurry",
                "scheduler" to "euler",
                "aspect_ratio" to "16:9",
                "backend_host" to "192.168.1.20:8081",
            ),
            ints = mapOf(
                "steps" to 12,
                "width" to 1024,
                "height" to 768,
                "effective_width" to 960,
                "effective_height" to 704,
                "ultrafix_tile_size" to 384,
            ),
            floats = mapOf(
                "cfg" to 4.5f,
                "denoise_strength" to 0.35f,
            ),
            longs = mapOf("seed" to 42L),
            booleans = mapOf(
                "use_opencl" to true,
                "ultrafix" to true,
                "has_image" to true,
                "has_mask" to true,
                "has_reference_images" to true,
            ),
        )

        val request = GenerationIntentParser.parseRequest("portrait", reader, "localhost:8081")

        assertEquals("portrait", request.prompt)
        assertEquals("blurry", request.negativePrompt)
        assertEquals(12, request.steps)
        assertEquals(4.5f, request.cfg)
        assertEquals(42L, request.seed)
        assertEquals(1024, request.width)
        assertEquals(768, request.height)
        assertEquals(960, request.effectiveWidth)
        assertEquals(704, request.effectiveHeight)
        assertEquals(0.35f, request.denoiseStrength)
        assertTrue(request.useOpenCl)
        assertEquals("euler", request.scheduler)
        assertEquals("16:9", request.aspectRatio)
        assertTrue(request.ultrafix)
        assertEquals(384, request.ultrafixTileSize)
        assertEquals("192.168.1.20:8081", request.backendHost)
        assertTrue(request.hasImage)
        assertTrue(request.hasMask)
        assertTrue(request.hasReferenceImages)
    }

    @Test
    fun parseRequestDistinguishesPresentZeroSeedFromMissingSeed() {
        val zeroSeed = GenerationIntentParser.parseRequest(
            "cat",
            FakeIntentReader(longs = mapOf("seed" to 0L)),
            "localhost:8081",
        )
        assertEquals(0L, zeroSeed.seed)

        val missingSeed = GenerationIntentParser.parseRequest(
            "cat",
            FakeIntentReader(),
            "localhost:8081",
        )
        assertNull(missingSeed.seed)

        val defaultLongWhenKeyPresent = GenerationIntentParser.parseRequest(
            "cat",
            FakeIntentReader(extraKeys = setOf("seed")),
            "localhost:8081",
        )
        assertEquals(0L, defaultLongWhenKeyPresent.seed)
    }

    @Test
    fun parseRequestEffectiveDimensionsFallBackToRequestedWidthAndHeight() {
        val request = GenerationIntentParser.parseRequest(
            "cat",
            FakeIntentReader(ints = mapOf("width" to 768, "height" to 1024)),
            "localhost:8081",
        )
        assertEquals(768, request.width)
        assertEquals(1024, request.height)
        assertEquals(768, request.effectiveWidth)
        assertEquals(1024, request.effectiveHeight)
    }

    @Test
    fun parseRequestKeepsExplicitEmptyStringsAndOnlyFallsBackOnNull() {
        val request = GenerationIntentParser.parseRequest(
            "cat",
            FakeIntentReader(
                strings = mapOf(
                    "negative_prompt" to "",
                    "scheduler" to "",
                    "aspect_ratio" to "",
                    "backend_host" to "",
                ),
            ),
            "localhost:8081",
        )
        assertEquals("", request.negativePrompt)
        assertEquals("", request.scheduler)
        assertEquals("", request.aspectRatio)
        assertEquals("", request.backendHost)
    }

    @Test
    fun parseRequestMapsAttachmentFlagsIndependently() {
        val request = GenerationIntentParser.parseRequest(
            "cat",
            FakeIntentReader(
                booleans = mapOf(
                    "ultrafix" to true,
                    "has_image" to false,
                    "has_mask" to true,
                    "has_reference_images" to true,
                ),
            ),
            "127.0.0.1:8081",
        )
        assertTrue(request.ultrafix)
        assertFalse(request.hasImage)
        assertTrue(request.hasMask)
        assertTrue(request.hasReferenceImages)
        assertEquals("127.0.0.1:8081", request.backendHost)
    }
}
