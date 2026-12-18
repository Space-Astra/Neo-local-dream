package io.github.xororz.localdream.ui.screens.modelrun

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationBatchTest {
    private fun request(
        seed: Long? = null,
        hasReferenceImages: Boolean = false,
        hasImage: Boolean = false,
        hasMask: Boolean = false,
    ) = GenerationBatchRequest(
        prompt = "a cat",
        negativePrompt = "blurry",
        steps = 20,
        cfg = 7f,
        seed = seed,
        width = 1024,
        height = 1024,
        effectiveWidth = 1024,
        effectiveHeight = 768,
        denoiseStrength = 0.6f,
        useOpenCl = false,
        scheduler = "dpm",
        aspectRatio = "4:3",
        hasReferenceImages = hasReferenceImages,
        hasImage = hasImage,
        hasMask = hasMask,
    )

    @Test
    fun effectiveBatchCount_pinsToSingleImageWhenSeedIsSet() {
        assertEquals(1, effectiveBatchCount("12345", 8))
        assertEquals(4, effectiveBatchCount("", 4))
        assertEquals(1, effectiveBatchCount("   ", 0))
        assertEquals(10, effectiveBatchCount("", 42))
        assertEquals(1, effectiveBatchCount("7", 0))
    }

    @Test
    fun toServiceExtras_mapsCoreFieldsForEachBatch() {
        val extras = request().toServiceExtras(batchIndex = 2, backendHost = "localhost:8081")
        assertEquals("a cat", extras["prompt"])
        assertEquals("blurry", extras["negative_prompt"])
        assertEquals(20, extras["steps"])
        assertEquals(7f, extras["cfg"])
        assertEquals(1024, extras["width"])
        assertEquals(1024, extras["height"])
        assertEquals(1024, extras["effective_width"])
        assertEquals(768, extras["effective_height"])
        assertEquals(0.6f, extras["denoise_strength"])
        assertEquals(false, extras["use_opencl"])
        assertEquals("dpm", extras["scheduler"])
        assertEquals("4:3", extras["aspect_ratio"])
        assertEquals(2, extras["batch_index"])
        assertEquals("localhost:8081", extras["backend_host"])
    }

    @Test
    fun toServiceExtras_omitsRandomSeedAndFalseFlags() {
        val extras = request(seed = null).toServiceExtras(0, "h")
        assertFalse(extras.containsKey("seed"))
        assertFalse(extras.containsKey("has_reference_images"))
        assertFalse(extras.containsKey("has_image"))
        assertFalse(extras.containsKey("has_mask"))

        val seeded = request(seed = 99L).toServiceExtras(1, "h")
        assertEquals(99L, seeded["seed"])
    }

    @Test
    fun toServiceExtras_emitsMaskOnlyWhenImageIsPresent() {
        val imageOnly = request(hasImage = true, hasMask = true).toServiceExtras(0, "h")
        assertEquals(true, imageOnly["has_image"])
        assertEquals(true, imageOnly["has_mask"])
        assertEquals(true, request(hasReferenceImages = true).toServiceExtras(0, "h")["has_reference_images"])

        val maskWithoutImage = request(hasImage = false, hasMask = true).toServiceExtras(0, "h")
        assertFalse(maskWithoutImage.containsKey("has_image"))
        assertFalse(maskWithoutImage.containsKey("has_mask"))
    }

    @Test
    fun runner_runsBatchesSequentiallyAndReportsProgress() = runBlocking {
        val events = mutableListOf<String>()
        var liveCfg = 7f
        val runner = GenerationBatchRunner(
            startBatch = { req, index ->
                events += "start:$index:${req.cfg}"
                liveCfg += 1f
            },
            awaitTerminal = { events += "terminal" },
            awaitServiceStopped = { events += "stopped" },
            resetServiceState = { events += "reset" },
        )
        val batchNumbers = mutableListOf<Int>()
        runner.run(
            count = 3,
            requestProvider = { request().copy(cfg = liveCfg) },
            onBatchStart = { batchNumbers += it },
            onFinished = { events += "finished" },
        )
        assertEquals(listOf(1, 2, 3), batchNumbers)
        assertEquals(
            listOf(
                "start:0:7.0", "terminal", "stopped", "reset",
                "start:1:8.0", "terminal", "stopped", "reset",
                "start:2:9.0", "terminal", "stopped", "reset",
                "finished",
            ),
            events,
        )
    }

    @Test
    fun runner_alwaysCallsOnFinishedWhenCancelled() = runBlocking {
        var finished = false
        val runner = GenerationBatchRunner(
            startBatch = { _, _ -> },
            awaitTerminal = { throw CancellationException("interrupted") },
            awaitServiceStopped = {},
            resetServiceState = {},
        )
        var cancelled = false
        try {
            runner.run(
                count = 2,
                requestProvider = { request() },
                onBatchStart = {},
                onFinished = { finished = true },
            )
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
        assertTrue(finished)
    }

    @Test
    fun runner_handlesZeroBatches() = runBlocking {
        var finished = false
        val runner = GenerationBatchRunner(
            startBatch = { _, _ -> error("must not start") },
            awaitTerminal = { error("must not wait") },
            awaitServiceStopped = {},
            resetServiceState = {},
        )
        runner.run(
            count = 0,
            requestProvider = { request() },
            onBatchStart = { error("must not start") },
            onFinished = { finished = true },
        )
        assertTrue(finished)
    }

    @Test
    fun progressState_derivesPercentAndEta() {
        val idle = GenerationProgressUiState()
        assertNull(idle.remainingMillis())
        assertEquals(0, idle.percent)

        val running = GenerationProgressUiState(
            visible = true,
            progress = 0.25f,
            startedAtMillis = 1_000L,
            clockMillis = 11_000L,
        )
        assertEquals(25, running.percent)
        assertEquals(30_000L, running.remainingMillis())

        // Clock before start (or missing start) yields no estimate.
        assertNull(running.copy(clockMillis = 500L).remainingMillis())
        assertNull(running.copy(startedAtMillis = null).remainingMillis())
        // Percent is clamped for out-of-range progress values.
        assertEquals(100, running.copy(progress = 2f).percent)
        assertEquals(0, running.copy(progress = -0.5f).percent)
    }
}
