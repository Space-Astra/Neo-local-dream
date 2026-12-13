package io.github.xororz.localdream.data.storage

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SharedComponentStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun simulatedHardLinkStrategy(): LinkStrategy = LinkStrategy { blob, target ->
        blob.copyTo(target, overwrite = true)
        LinkMode.HARD_LINK
    }

    private fun failingLinkStrategy(): LinkStrategy = LinkStrategy { _, _ -> null }

    @Test
    fun ingestAndMaterializeTracksRefCountAndReclaimsWhenLastModelDeleted() {
        val sharedRoot = tempFolder.newFolder("shared_blobs")
        val modelsRoot = tempFolder.newFolder("models")
        val engine = SharedComponentStoreEngine(
            rootDirProvider = { sharedRoot },
            linkStrategy = simulatedHardLinkStrategy(),
        )

        val downloadedPart = tempFolder.newFile("vae.part")
        val payload = ByteArray(4096) { (it % 251).toByte() }
        downloadedPart.writeBytes(payload)

        val model1Target = File(File(modelsRoot, "qwen_image_2_1"), "vae.safetensors")
        val ingestResult = engine.ingestFromDownloadedFile(
            sharedKey = "vae_qwen_image_2_1",
            fileName = "vae.safetensors",
            sourceRemote = "Comfy-Org/Qwen-Image-2.1/resolve/main/vae/qwen_image_2.1_vae_bf16.safetensors",
            sha256 = null,
            downloadedFile = downloadedPart,
            modelId = "qwen_image_2_1",
            targetFile = model1Target,
            allowLink = true,
        )

        assertEquals(LinkMode.HARD_LINK, ingestResult.linkMode)
        assertTrue(model1Target.isFile)
        assertEquals(4096L, model1Target.length())
        assertEquals(setOf("qwen_image_2_1"), ingestResult.record.refModelIds)

        val model2Target = File(File(modelsRoot, "qwen_image_2_1_turbo"), "vae.safetensors")
        val reuseResult = engine.materializeIntoModel(
            sharedKey = "vae_qwen_image_2_1",
            modelId = "qwen_image_2_1_turbo",
            targetFile = model2Target,
            allowLink = true,
        )
        assertNotNull(reuseResult)
        assertEquals(LinkMode.HARD_LINK, reuseResult!!.linkMode)
        assertTrue(model2Target.isFile)
        assertEquals(setOf("qwen_image_2_1", "qwen_image_2_1_turbo"), reuseResult.record.refModelIds)

        val stats = engine.storageStats()
        assertEquals(1, stats.blobCount)
        assertEquals(4096L, stats.physicalBytes)
        assertEquals(4096L, stats.estimatedSavedBytes)

        // Delete first model: blob stays alive with 1 remaining ref.
        val reclaimedAfterFirst = engine.releaseModelRefs("qwen_image_2_1")
        assertEquals(0, reclaimedAfterFirst)
        assertTrue(engine.blobFileFor("vae_qwen_image_2_1", "vae.safetensors").isFile)
        assertEquals(0L, engine.storageStats().estimatedSavedBytes)

        // Delete second (last) model: blob directory is garbage collected.
        val reclaimedAfterSecond = engine.releaseModelRefs("qwen_image_2_1_turbo")
        assertEquals(1, reclaimedAfterSecond)
        assertFalse(engine.blobFileFor("vae_qwen_image_2_1", "vae.safetensors").exists())
        assertTrue(engine.listAvailableBlobs().isEmpty())
    }

    @Test
    fun fallsBackToCopyWhenLinksDisallowedOrUnsupported() {
        val sharedRoot = tempFolder.newFolder("shared_copy")
        val modelsRoot = tempFolder.newFolder("models_copy")
        var linkInvoked = false
        val engine = SharedComponentStoreEngine(
            rootDirProvider = { sharedRoot },
            linkStrategy = LinkStrategy { _, _ ->
                linkInvoked = true
                null
            },
        )

        val downloadedPart = tempFolder.newFile("llm.part")
        downloadedPart.writeText("fake-gguf-payload")
        val targetA = File(File(modelsRoot, "model_a"), "llm.gguf")
        val resA = engine.ingestFromDownloadedFile(
            sharedKey = "llm_qwen3_vl_4b_q4_0",
            fileName = "llm.gguf",
            sourceRemote = "bartowski/test/llm.gguf",
            sha256 = null,
            downloadedFile = downloadedPart,
            modelId = "model_a",
            targetFile = targetA,
            allowLink = false,
        )
        assertFalse("Link strategy must not run on FUSE/Downloads storage", linkInvoked)
        assertEquals(LinkMode.COPY, resA.linkMode)

        val targetB = File(File(modelsRoot, "model_b"), "llm.gguf")
        val resB = engine.materializeIntoModel(
            sharedKey = "llm_qwen3_vl_4b_q4_0",
            modelId = "model_b",
            targetFile = targetB,
            allowLink = true,
        )
        assertTrue(linkInvoked)
        assertEquals(LinkMode.COPY, resB!!.linkMode)
        assertEquals("fake-gguf-payload", targetB.readText())
        assertEquals(0L, engine.storageStats().estimatedSavedBytes)
    }

    @Test
    fun renameModelRefPreservesBlobOwnershipAndRejectsBadSha256() {
        val sharedRoot = tempFolder.newFolder("shared_rename")
        val modelsRoot = tempFolder.newFolder("models_rename")
        val engine = SharedComponentStoreEngine(
            rootDirProvider = { sharedRoot },
            linkStrategy = failingLinkStrategy(),
        )

        val part = tempFolder.newFile("tok.part")
        part.writeText("""{"version":"1.0"}""")
        val expectedSha = SharedComponentStoreEngine.computeSha256(part)

        val target = File(File(modelsRoot, "custom_old"), "tokenizer.json")
        engine.ingestFromDownloadedFile(
            sharedKey = "tok_qwen3_vl_4b",
            fileName = "tokenizer.json",
            sourceRemote = "Qwen/test/tokenizer.json",
            sha256 = expectedSha,
            downloadedFile = part,
            modelId = "custom_old",
            targetFile = target,
            allowLink = false,
        )

        assertNotNull(engine.resolveReusableBlob("tok_qwen3_vl_4b", expectedSha256 = expectedSha))
        assertNull(engine.resolveReusableBlob("tok_qwen3_vl_4b", expectedSha256 = "0".repeat(64)))

        engine.renameModelRef("custom_old", "custom_new")
        assertEquals(0, engine.releaseModelRefs("custom_old"))
        assertTrue(engine.blobFileFor("tok_qwen3_vl_4b", "tokenizer.json").isFile)
        assertEquals(1, engine.releaseModelRefs("custom_new"))
        assertFalse(engine.blobFileFor("tok_qwen3_vl_4b", "tokenizer.json").exists())
    }
}
