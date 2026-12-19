package io.github.xororz.localdream.service.background

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationStreamParserTest {
    @Test
    fun parseLineIgnoresNonDataLinesAndUnknownEventTypes() {
        assertTrue(GenerationStreamParser.parseLine("") is GenerationStreamEvent.Ignore)
        assertTrue(GenerationStreamParser.parseLine("event: progress") is GenerationStreamEvent.Ignore)
        assertTrue(GenerationStreamParser.parseLine("data:{\"type\":\"progress\"}") is GenerationStreamEvent.Ignore)
        assertTrue(GenerationStreamParser.parseLine(" data: {\"type\":\"progress\"}") is GenerationStreamEvent.Ignore)
        assertTrue(GenerationStreamParser.parseLine("data: {\"type\":\"heartbeat\"}") is GenerationStreamEvent.Ignore)
        assertTrue(GenerationStreamParser.parseLine("data: {}") is GenerationStreamEvent.Ignore)
    }

    @Test
    fun parseLineRecognizesDoneWithSurroundingWhitespace() {
        assertEquals(GenerationStreamEvent.Done, GenerationStreamParser.parseLine("data: [DONE]"))
        assertEquals(GenerationStreamEvent.Done, GenerationStreamParser.parseLine("data:   [DONE]  "))
    }

    @Test
    fun parseLineParsesProgressEvent() {
        val event = GenerationStreamParser.parseLine(
            "data: {\"type\":\"progress\",\"step\":3,\"total_steps\":4,\"image\":\"abc\",\"format\":\"jpeg\"}",
        ) as GenerationStreamEvent.Progress

        assertEquals(0.75f, event.progress)
        assertEquals(3, event.step)
        assertEquals(4, event.totalSteps)
        assertEquals("abc", event.image)
        assertEquals("jpeg", event.format)
    }

    @Test
    fun parseLineProgressUsesDefaultsWhenOptionalsMissing() {
        val event = GenerationStreamParser.parseLine(
            "data: {\"type\":\"progress\"}",
        ) as GenerationStreamEvent.Progress

        assertEquals(0, event.step)
        assertEquals(0, event.totalSteps)
        assertTrue(event.progress.isNaN())
        assertEquals("", event.image)
        assertEquals("raw", event.format)

        val half = GenerationStreamParser.parseLine(
            "data: {\"type\":\"progress\",\"step\":2,\"total_steps\":4}",
        ) as GenerationStreamEvent.Progress
        assertEquals(0.5f, half.progress)
    }

    @Test
    fun parseLineParsesCompleteEventFieldsAndDefaults() {
        val minimal = GenerationStreamParser.parseLine(
            "data: {\"type\":\"complete\",\"image\":\"abc\"}",
        ) as GenerationStreamEvent.Complete
        assertEquals("abc", minimal.image)
        assertNull(minimal.seed)
        assertEquals(512, minimal.width)
        assertEquals(512, minimal.height)
        assertEquals(3, minimal.channels)
        assertEquals("raw", minimal.format)

        val full = GenerationStreamParser.parseLine(
            "data: {\"type\":\"complete\",\"image\":\"xyz\",\"seed\":0,\"width\":1024,\"height\":768," +
                "\"channels\":4,\"format\":\"png\"}",
        ) as GenerationStreamEvent.Complete
        assertEquals("xyz", full.image)
        assertEquals(0L, full.seed)
        assertEquals(1024, full.width)
        assertEquals(768, full.height)
        assertEquals(4, full.channels)
        assertEquals("png", full.format)

        val sentinelSeed = GenerationStreamParser.parseLine(
            "data: {\"type\":\"complete\",\"image\":\"xyz\",\"seed\":-1}",
        ) as GenerationStreamEvent.Complete
        assertNull(sentinelSeed.seed)
    }

    @Test
    fun parseLineParsesErrorEventWithFallbackMessage() {
        val explicit = GenerationStreamParser.parseLine(
            "data: {\"type\":\"error\",\"message\":\"out of memory\"}",
        ) as GenerationStreamEvent.Error
        assertEquals("out of memory", explicit.message)

        val fallback = GenerationStreamParser.parseLine(
            "data: {\"type\":\"error\"}",
        ) as GenerationStreamEvent.Error
        assertEquals("unknown error", fallback.message)
    }

    @Test
    fun parseLineTrimsPayloadAndRejectsMalformedJson() {
        val png = GenerationStreamParser.parseLine(
            "data:   {\"type\":\"complete\",\"image\":\"x\",\"format\":\"png\"}   ",
        ) as GenerationStreamEvent.Complete
        assertEquals("png", png.format)

        assertThrows(JSONException::class.java) {
            GenerationStreamParser.parseLine("data: {not-json")
        }
    }
}
