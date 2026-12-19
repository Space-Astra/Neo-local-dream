package io.github.xororz.localdream.data.storage.shared

import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SharedComponentHashTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sha256MatchesKnownVectorsAndStreamsFilesLargerThanBuffer() {
        val empty = tempFolder.newFile("empty.bin")
        val abc = tempFolder.newFile("abc.bin").apply { writeText("abc") }

        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            SharedComponentHash.sha256(empty),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            SharedComponentHash.sha256(abc),
        )

        val payload = ByteArray(200_000) { ((it * 31) % 251).toByte() }
        val large = tempFolder.newFile("large.bin").apply { writeBytes(payload) }
        val expected = MessageDigest.getInstance("SHA-256").digest(payload)
            .joinToString("") { "%02x".format(it) }
        assertEquals(expected, SharedComponentHash.sha256(large))
    }

    @Test
    fun matchesExpectedAcceptsWithoutHashingWhenNoExpectationsAreGiven() {
        var hashCalls = 0
        val compute: () -> String = {
            hashCalls++
            error("hash must not be computed")
        }

        assertTrue(
            SharedComponentHash.matchesExpected(
                actualSize = 123L,
                cachedSha256 = null,
                expectedSize = -1L,
                expectedSha256 = null,
                computeSha256 = compute,
            ),
        )
        assertTrue(
            SharedComponentHash.matchesExpected(
                actualSize = 123L,
                cachedSha256 = "stale",
                expectedSize = 0L,
                expectedSha256 = "   ",
                computeSha256 = compute,
            ),
        )
        assertEquals(0, hashCalls)
    }

    @Test
    fun matchesExpectedRejectsSizeMismatchBeforeComputingHash() {
        var hashCalls = 0
        val matched = SharedComponentHash.matchesExpected(
            actualSize = 4095L,
            cachedSha256 = null,
            expectedSize = 4096L,
            expectedSha256 = "a".repeat(64),
            computeSha256 = {
                hashCalls++
                "a".repeat(64)
            },
        )

        assertFalse(matched)
        assertEquals(0, hashCalls)
    }

    @Test
    fun matchesExpectedReusesCaseInsensitiveCachedShaWithoutReadingFile() {
        var hashCalls = 0
        val expected = "ABCDEF0123456789".repeat(4)
        val matched = SharedComponentHash.matchesExpected(
            actualSize = 4096L,
            cachedSha256 = expected.lowercase(),
            expectedSize = 4096L,
            expectedSha256 = expected,
            computeSha256 = {
                hashCalls++
                error("cached digest should be reused")
            },
        )

        assertTrue(matched)
        assertEquals(0, hashCalls)
    }

    @Test
    fun matchesExpectedRecomputesWhenCachedShaMissingOrDifferent() {
        val expected = "abcdef0123456789".repeat(4)
        var hashCalls = 0
        val compute: () -> String = {
            hashCalls++
            expected.uppercase()
        }

        assertTrue(
            SharedComponentHash.matchesExpected(
                actualSize = 10L,
                cachedSha256 = "0".repeat(64),
                expectedSize = 10L,
                expectedSha256 = expected,
                computeSha256 = compute,
            ),
        )
        assertEquals(1, hashCalls)

        assertTrue(
            SharedComponentHash.matchesExpected(
                actualSize = 10L,
                cachedSha256 = null,
                expectedSize = -1L,
                expectedSha256 = expected,
                computeSha256 = compute,
            ),
        )
        assertEquals(2, hashCalls)
    }

    @Test
    fun matchesExpectedRejectsWhenComputedShaDoesNotMatch() {
        var hashCalls = 0
        val matched = SharedComponentHash.matchesExpected(
            actualSize = 10L,
            cachedSha256 = null,
            expectedSize = 10L,
            expectedSha256 = "a".repeat(64),
            computeSha256 = {
                hashCalls++
                "b".repeat(64)
            },
        )

        assertFalse(matched)
        assertEquals(1, hashCalls)
    }

    @Test
    fun matchesExpectedRejectsWhenCachedShaDiffersAndFileBytesAlsoDiffer() {
        val realFile = tempFolder.newFile("payload.bin").apply { writeText("corrupted") }
        val actualSha = SharedComponentHash.sha256(realFile)
        val expectedSha = "f".repeat(64)

        assertFalse(
            SharedComponentHash.matchesExpected(
                actualSize = realFile.length(),
                cachedSha256 = "cached-stale-sha",
                expectedSize = realFile.length(),
                expectedSha256 = expectedSha,
                computeSha256 = { actualSha },
            ),
        )
        assertTrue(
            SharedComponentHash.matchesExpected(
                actualSize = realFile.length(),
                cachedSha256 = "cached-stale-sha",
                expectedSize = realFile.length(),
                expectedSha256 = actualSha.uppercase(),
                computeSha256 = { SharedComponentHash.sha256(realFile) },
            ),
        )
    }
}
