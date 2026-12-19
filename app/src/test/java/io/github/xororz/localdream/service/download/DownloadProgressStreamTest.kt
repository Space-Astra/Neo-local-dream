package io.github.xororz.localdream.service.download

import io.github.xororz.localdream.service.DownloadProgressSink
import io.github.xororz.localdream.service.EmaSpeedEstimator
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private data class RecordedProgress(
    val modelId: String,
    val modelName: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val etaSeconds: Long,
    val reusedComponents: Int,
)

private class RecordingProgressSink : DownloadProgressSink {
    val events = mutableListOf<RecordedProgress>()
    val verifying = mutableListOf<String>()
    val extracting = mutableListOf<Pair<String, String>>()

    override fun onProgress(
        modelId: String,
        modelName: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        reusedComponents: Int,
    ) {
        events += RecordedProgress(
            modelId = modelId,
            modelName = modelName,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            speedBytesPerSec = speedBytesPerSec,
            etaSeconds = etaSeconds,
            reusedComponents = reusedComponents,
        )
    }

    override fun onVerifying(modelName: String) {
        verifying += modelName
    }

    override fun onExtracting(modelId: String, modelName: String) {
        extracting += modelId to modelName
    }
}

private class ScriptedInputStream(private val chunks: List<ByteArray>) : InputStream() {
    private var index = 0
    private var offset = 0

    override fun read(): Int {
        if (index >= chunks.size) return -1
        val chunk = chunks[index]
        if (offset >= chunk.size) {
            index++
            offset = 0
            return read()
        }
        val value = chunk[offset].toInt() and 0xFF
        offset++
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (index >= chunks.size) return -1
        val chunk = chunks[index]
        val remaining = chunk.size - offset
        if (remaining <= 0) {
            index++
            offset = 0
            return read(b, off, len)
        }
        val count = minOf(len, remaining)
        System.arraycopy(chunk, offset, b, off, count)
        offset += count
        if (offset >= chunk.size) {
            index++
            offset = 0
        }
        return count
    }
}

class DownloadProgressStreamTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun appendStreamPreservesExistingBytesAndReportsPackageAdjustedProgress() {
        val part = tempFolder.newFile("model.part")
        part.writeText("abc")
        val sink = RecordingProgressSink()

        streamDownloadBody(
            input = ByteArrayInputStream("def".toByteArray()),
            partFile = part,
            append = true,
            startOffset = 3L,
            finalFileBytes = 6L,
            packageOffset = 10L,
            packageTotal = 16L,
            modelId = "m1",
            modelName = "Model 1",
            reusedComponents = 2,
            estimator = EmaSpeedEstimator(),
            sink = sink,
            nowMs = { 5_000L },
            mismatchMessage = { _, _ -> "unexpected mismatch" },
        )

        assertEquals("abcdef", part.readText())
        assertEquals(
            listOf(
                RecordedProgress(
                    modelId = "m1",
                    modelName = "Model 1",
                    downloadedBytes = 16L,
                    totalBytes = 16L,
                    speedBytesPerSec = 0L,
                    etaSeconds = 0L,
                    reusedComponents = 2,
                ),
            ),
            sink.events,
        )
        assertTrue(sink.verifying.isEmpty())
        assertTrue(sink.extracting.isEmpty())
    }

    @Test
    fun overwriteStreamTruncatesExistingFileAndFallsBackToFinalFileBytes() {
        val part = tempFolder.newFile("model.part")
        part.writeText("old-data")
        val sink = RecordingProgressSink()

        streamDownloadBody(
            input = ByteArrayInputStream("new-content".toByteArray()),
            partFile = part,
            append = false,
            startOffset = 0L,
            finalFileBytes = 11L,
            packageOffset = 0L,
            packageTotal = 0L,
            modelId = "m2",
            modelName = "Model 2",
            reusedComponents = 0,
            estimator = EmaSpeedEstimator(),
            sink = sink,
            nowMs = { 8_000L },
            mismatchMessage = { _, _ -> "unexpected mismatch" },
        )

        assertEquals("new-content", part.readText())
        assertEquals(1, sink.events.size)
        val event = sink.events.single()
        assertEquals(11L, event.downloadedBytes)
        assertEquals(11L, event.totalBytes)
        assertEquals(0L, event.speedBytesPerSec)
        assertEquals(0L, event.etaSeconds)
    }

    @Test
    fun intermediateChunkInsideIntervalIsThrottledWhileSpeedAndEtaUpdateLater() {
        val part = tempFolder.newFile("throttled.part")
        val sink = RecordingProgressSink()
        val times = ArrayDeque(listOf(10_000L, 10_000L, 10_100L, 10_500L))

        streamDownloadBody(
            input = ScriptedInputStream(listOf("abc".toByteArray(), "defg".toByteArray(), "hijkl".toByteArray())),
            partFile = part,
            append = false,
            startOffset = 0L,
            finalFileBytes = 12L,
            packageOffset = 0L,
            packageTotal = 20L,
            modelId = "m3",
            modelName = "Model 3",
            reusedComponents = 1,
            estimator = EmaSpeedEstimator(),
            sink = sink,
            nowMs = { times.removeFirst() },
            mismatchMessage = { _, _ -> "unexpected mismatch" },
        )

        assertEquals("abcdefghijkl", part.readText())
        assertTrue(times.isEmpty())
        assertEquals(
            listOf(
                RecordedProgress(
                    modelId = "m3",
                    modelName = "Model 3",
                    downloadedBytes = 3L,
                    totalBytes = 20L,
                    speedBytesPerSec = 0L,
                    etaSeconds = -1L,
                    reusedComponents = 1,
                ),
                RecordedProgress(
                    modelId = "m3",
                    modelName = "Model 3",
                    downloadedBytes = 12L,
                    totalBytes = 20L,
                    speedBytesPerSec = 24L,
                    etaSeconds = 1L,
                    reusedComponents = 1,
                ),
            ),
            sink.events,
        )
    }

    @Test
    fun finalChunkForcesProgressUpdateInsideInterval() {
        val part = tempFolder.newFile("final.part")
        val sink = RecordingProgressSink()
        val times = ArrayDeque(listOf(10_000L, 10_000L, 10_100L))

        streamDownloadBody(
            input = ScriptedInputStream(listOf("ab".toByteArray(), "c".toByteArray())),
            partFile = part,
            append = false,
            startOffset = 0L,
            finalFileBytes = 3L,
            packageOffset = 0L,
            packageTotal = 0L,
            modelId = "m4",
            modelName = "Model 4",
            reusedComponents = 0,
            estimator = EmaSpeedEstimator(),
            sink = sink,
            nowMs = { times.removeFirst() },
            mismatchMessage = { _, _ -> "unexpected mismatch" },
        )

        assertEquals("abc", part.readText())
        assertTrue(times.isEmpty())
        assertEquals(2, sink.events.size)
        assertEquals(2L, sink.events[0].downloadedBytes)
        assertEquals(3L, sink.events[1].downloadedBytes)
        assertEquals(3L, sink.events[1].totalBytes)
        assertEquals(0L, sink.events[1].etaSeconds)
    }

    @Test
    fun incompleteBodyThrowsFormattedMismatchAfterKeepingReceivedBytes() {
        val part = tempFolder.newFile("short.part")
        val sink = RecordingProgressSink()
        var thrown: IOException? = null

        try {
            streamDownloadBody(
                input = ByteArrayInputStream("abc".toByteArray()),
                partFile = part,
                append = false,
                startOffset = 0L,
                finalFileBytes = 5L,
                packageOffset = 0L,
                packageTotal = 0L,
                modelId = "m5",
                modelName = "Model 5",
                reusedComponents = 0,
                estimator = EmaSpeedEstimator(),
                sink = sink,
                nowMs = { 9_000L },
                mismatchMessage = { downloaded, finalBytes -> "short $downloaded/$finalBytes" },
            )
        } catch (e: IOException) {
            thrown = e
        }

        assertEquals("short 3/5", thrown?.message)
        assertEquals("abc", part.readText())
    }
}
