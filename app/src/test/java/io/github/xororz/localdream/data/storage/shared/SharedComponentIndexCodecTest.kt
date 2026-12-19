package io.github.xororz.localdream.data.storage.shared

import io.github.xororz.localdream.data.storage.LinkMode
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SharedComponentIndexCodecTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun record(
        sharedKey: String = "vae_qwen_image_2_1",
        fileName: String = "vae.safetensors",
        sha256: String? = "a".repeat(64),
    ) = SharedBlobRecord(
        sharedKey = sharedKey,
        fileName = fileName,
        sizeBytes = 4096L,
        sourceRemote = "Comfy-Org/vae.safetensors",
        sha256 = sha256,
        refModelIds = setOf("qwen_image_2_1", "qwen_image_2_1_turbo"),
        linkModes = mapOf(
            "qwen_image_2_1" to LinkMode.HARD_LINK,
            "qwen_image_2_1_turbo" to LinkMode.COPY,
        ),
    )

    @Test
    fun fileNameMatchesPublicStoreConstantValue() {
        assertEquals("shared_index.json", SharedComponentIndexCodec.FILE_NAME)
    }

    @Test
    fun encodeAndDecodeRoundTripPreservesRecordsAndOrder() {
        val first = record()
        val second = record(
            sharedKey = "llm_qwen3_vl_4b_q4_0",
            fileName = "llm.gguf",
            sha256 = null,
        ).copy(
            sizeBytes = 8192L,
            sourceRemote = "bartowski/llm.gguf",
            refModelIds = setOf("custom_a"),
            linkModes = mapOf("custom_a" to LinkMode.SYMLINK),
        )
        val index = linkedMapOf(first.sharedKey to first, second.sharedKey to second)

        val decoded = SharedComponentIndexCodec.decode(SharedComponentIndexCodec.encode(index, version = 1))

        assertEquals(listOf(first.sharedKey, second.sharedKey), decoded.keys.toList())
        assertEquals(first, decoded[first.sharedKey])
        assertEquals(second, decoded[second.sharedKey])
    }

    @Test
    fun encodeSortsRefIdsAndOmitsBlankSha256() {
        val record = record(sha256 = null).copy(
            refModelIds = setOf("model_z", "model_a", "model_m"),
        )
        val index = linkedMapOf(record.sharedKey to record)

        val root = JSONObject(SharedComponentIndexCodec.encode(index, version = 3))
        assertEquals(3, root.getInt("version"))
        val encoded = root.getJSONArray("blobs").getJSONObject(0)
        assertEquals(record.sharedKey, encoded.getString("sharedKey"))
        assertEquals(record.fileName, encoded.getString("fileName"))
        assertEquals(record.sizeBytes, encoded.getLong("sizeBytes"))
        assertEquals(record.sourceRemote, encoded.getString("sourceRemote"))
        assertFalse(encoded.has("sha256"))

        val refs = encoded.getJSONArray("refModelIds")
        assertEquals(3, refs.length())
        assertEquals("model_a", refs.getString(0))
        assertEquals("model_m", refs.getString(1))
        assertEquals("model_z", refs.getString(2))
        assertEquals("HARD_LINK", encoded.getJSONObject("linkModes").getString("qwen_image_2_1"))
        assertEquals("COPY", encoded.getJSONObject("linkModes").getString("qwen_image_2_1_turbo"))

        val blankSha = record(sha256 = "   ")
        val blankRoot = JSONObject(SharedComponentIndexCodec.encode(mapOf(blankSha.sharedKey to blankSha), 1))
        assertFalse(blankRoot.getJSONArray("blobs").getJSONObject(0).has("sha256"))

        val withSha = record(sha256 = "deadbeef")
        val shaRoot = JSONObject(SharedComponentIndexCodec.encode(mapOf(withSha.sharedKey to withSha), 1))
        assertEquals("deadbeef", shaRoot.getJSONArray("blobs").getJSONObject(0).getString("sha256"))
    }

    @Test
    fun decodeTrimsFieldsFiltersInvalidEntriesAndDropsUnknownLinkModes() {
        val raw = """
            {
              "version": 1,
              "blobs": [
                {
                  "sharedKey": "  vae_qwen_image_2_1  ",
                  "fileName": "  vae.safetensors  ",
                  "sizeBytes": 123,
                  "sourceRemote": "  repo/vae.safetensors  ",
                  "sha256": "  ABCD  ",
                  "refModelIds": [" m1 ", "", "   ", "m2", "m1"],
                  "linkModes": {"m1": "HARD_LINK", "m2": "BOGUS", "m3": "COPY", "m4": "copy"}
                },
                "not-an-object",
                {"sharedKey": "../escape", "fileName": "vae.safetensors"},
                {"sharedKey": "valid_key", "fileName": "a/b.bin"},
                {"sharedKey": "minimal_key", "fileName": "minimal.bin"}
              ]
            }
        """.trimIndent()

        val decoded = SharedComponentIndexCodec.decode(raw)

        assertEquals(listOf("vae_qwen_image_2_1", "minimal_key"), decoded.keys.toList())
        val full = decoded.getValue("vae_qwen_image_2_1")
        assertEquals("vae_qwen_image_2_1", full.sharedKey)
        assertEquals("vae.safetensors", full.fileName)
        assertEquals(123L, full.sizeBytes)
        assertEquals("  repo/vae.safetensors  ", full.sourceRemote)
        assertEquals("ABCD", full.sha256)
        assertEquals(setOf("m1", "m2"), full.refModelIds)
        assertEquals(
            mapOf("m1" to LinkMode.HARD_LINK, "m3" to LinkMode.COPY),
            full.linkModes,
        )

        val minimal = decoded.getValue("minimal_key")
        assertEquals("minimal.bin", minimal.fileName)
        assertEquals(0L, minimal.sizeBytes)
        assertEquals("", minimal.sourceRemote)
        assertNull(minimal.sha256)
        assertTrue(minimal.refModelIds.isEmpty())
        assertTrue(minimal.linkModes.isEmpty())
    }

    @Test
    fun decodeAcceptsMissingBlobsAndLastDuplicateKeyWins() {
        assertTrue(SharedComponentIndexCodec.decode("{}").isEmpty())
        assertTrue(SharedComponentIndexCodec.decode("""{"version":1,"blobs":null}""").isEmpty())

        val duplicate = """
            {
              "blobs": [
                {"sharedKey": "tok_key", "fileName": "first.json", "sizeBytes": 1},
                {"sharedKey": "tok_key", "fileName": "second.json", "sizeBytes": 2}
              ]
            }
        """.trimIndent()
        val decoded = SharedComponentIndexCodec.decode(duplicate)
        assertEquals(listOf("tok_key"), decoded.keys.toList())
        assertEquals("second.json", decoded.getValue("tok_key").fileName)
        assertEquals(2L, decoded.getValue("tok_key").sizeBytes)
    }

    @Test
    fun decodeThrowsOnMalformedJsonButReadOrEmptyReturnsEmptyMap() {
        assertThrows(Exception::class.java) { SharedComponentIndexCodec.decode("not-json") }

        val malformed = tempFolder.newFile("malformed.json").apply { writeText("not-json") }
        val emptyFile = tempFolder.newFile("empty.json")
        val missing = File(tempFolder.root, "missing.json")
        val valid = tempFolder.newFile("valid.json").apply {
            writeText(SharedComponentIndexCodec.encode(mapOf("tok_key" to record(sharedKey = "tok_key")), 1))
        }

        assertTrue(SharedComponentIndexCodec.readOrEmpty(malformed).isEmpty())
        assertTrue(SharedComponentIndexCodec.readOrEmpty(emptyFile).isEmpty())
        assertTrue(SharedComponentIndexCodec.readOrEmpty(missing).isEmpty())
        assertEquals(setOf("tok_key"), SharedComponentIndexCodec.readOrEmpty(valid).keys)
    }

    @Test
    fun writeCreatesRootWritesManifestAndReplacesPreviousContents() {
        val root = File(tempFolder.root, "shared_blobs")
        val first = record()
        SharedComponentIndexCodec.write(root, linkedMapOf(first.sharedKey to first), version = 1)

        val indexFile = File(root, SharedComponentIndexCodec.FILE_NAME)
        assertTrue(indexFile.isFile)
        assertFalse(File(root, "${SharedComponentIndexCodec.FILE_NAME}.tmp").exists())
        val firstDecoded = SharedComponentIndexCodec.readOrEmpty(indexFile)
        assertEquals(first, firstDecoded[first.sharedKey])

        val second = record(sharedKey = "tok_qwen3_vl_4b", fileName = "tokenizer.json").copy(
            refModelIds = setOf("custom_new"),
            linkModes = mapOf("custom_new" to LinkMode.COPY),
        )
        SharedComponentIndexCodec.write(root, linkedMapOf(second.sharedKey to second), version = 1)

        assertFalse(File(root, "${SharedComponentIndexCodec.FILE_NAME}.tmp").exists())
        val secondDecoded = SharedComponentIndexCodec.readOrEmpty(indexFile)
        assertEquals(setOf(second.sharedKey), secondDecoded.keys)
        assertEquals(second, secondDecoded[second.sharedKey])
        assertNull(secondDecoded[first.sharedKey])
    }

    @Test
    fun writeAndReadEmptyIndexProduceEmptyMap() {
        val root = File(tempFolder.root, "shared_empty")
        SharedComponentIndexCodec.write(root, emptyMap(), version = 1)

        val indexFile = File(root, SharedComponentIndexCodec.FILE_NAME)
        assertTrue(indexFile.isFile)
        val decoded = SharedComponentIndexCodec.readOrEmpty(indexFile)
        assertTrue(decoded.isEmpty())
    }
}
