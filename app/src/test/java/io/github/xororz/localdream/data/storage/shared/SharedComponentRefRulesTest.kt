package io.github.xororz.localdream.data.storage.shared

import io.github.xororz.localdream.data.storage.LinkMode
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.data.storage.SharedStoreStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedComponentRefRulesTest {
    private fun record(
        refs: Set<String> = emptySet(),
        modes: Map<String, LinkMode> = emptyMap(),
    ) = SharedBlobRecord(
        sharedKey = "llm_qwen3_vl_4b",
        fileName = "llm.gguf",
        sizeBytes = 100L,
        sourceRemote = "org/repo/llm.gguf",
        sha256 = "cached-sha",
        refModelIds = refs,
        linkModes = modes,
    )

    @Test
    fun withNewBlobRefStartsRecordWithMetadataAndFirstReference() {
        val created = SharedComponentRefRules.withNewBlobRef(
            previous = null,
            sharedKey = "vae_qwen_image_2_1",
            fileName = "vae.safetensors",
            sizeBytes = 4096L,
            sourceRemote = "Comfy-Org/vae.safetensors",
            sha256 = "abc123",
            modelId = "qwen_image_2_1",
            mode = LinkMode.HARD_LINK,
        )

        assertEquals("vae_qwen_image_2_1", created.sharedKey)
        assertEquals("vae.safetensors", created.fileName)
        assertEquals(4096L, created.sizeBytes)
        assertEquals("Comfy-Org/vae.safetensors", created.sourceRemote)
        assertEquals("abc123", created.sha256)
        assertEquals(setOf("qwen_image_2_1"), created.refModelIds)
        assertEquals(mapOf("qwen_image_2_1" to LinkMode.HARD_LINK), created.linkModes)
    }

    @Test
    fun withNewBlobRefPreservesPreviousRefsAndLinkModes() {
        val previous = record(
            refs = setOf("model_a", "model_b"),
            modes = mapOf("model_a" to LinkMode.HARD_LINK, "model_b" to LinkMode.COPY),
        ).copy(sharedKey = "vae_qwen_image_2_1", fileName = "vae.safetensors", sha256 = "old-sha")

        val updated = SharedComponentRefRules.withNewBlobRef(
            previous = previous,
            sharedKey = "vae_qwen_image_2_1",
            fileName = "vae_v2.safetensors",
            sizeBytes = 8192L,
            sourceRemote = "Comfy-Org/vae_v2.safetensors",
            sha256 = "new-sha",
            modelId = "model_c",
            mode = LinkMode.SYMLINK,
        )

        assertEquals("vae_v2.safetensors", updated.fileName)
        assertEquals(8192L, updated.sizeBytes)
        assertEquals("Comfy-Org/vae_v2.safetensors", updated.sourceRemote)
        assertEquals("new-sha", updated.sha256)
        assertEquals(setOf("model_a", "model_b", "model_c"), updated.refModelIds)
        assertEquals(
            mapOf(
                "model_a" to LinkMode.HARD_LINK,
                "model_b" to LinkMode.COPY,
                "model_c" to LinkMode.SYMLINK,
            ),
            updated.linkModes,
        )
    }

    @Test
    fun withNewBlobRefReplacesLinkModeWhenSameModelIsReingested() {
        val previous = record(
            refs = setOf("model_a"),
            modes = mapOf("model_a" to LinkMode.HARD_LINK),
        )

        val updated = SharedComponentRefRules.withNewBlobRef(
            previous = previous,
            sharedKey = previous.sharedKey,
            fileName = previous.fileName,
            sizeBytes = 200L,
            sourceRemote = previous.sourceRemote,
            sha256 = previous.sha256,
            modelId = "model_a",
            mode = LinkMode.COPY,
        )

        assertEquals(setOf("model_a"), updated.refModelIds)
        assertEquals(mapOf("model_a" to LinkMode.COPY), updated.linkModes)
        assertEquals(200L, updated.sizeBytes)
    }

    @Test
    fun resolveIngestedSha256LowercasesIncomingAndFallsBackOnlyWhenNull() {
        assertEquals("abcdef", SharedComponentRefRules.resolveIngestedSha256("ABCDEF", "old"))
        assertEquals("newsha", SharedComponentRefRules.resolveIngestedSha256("newsha", "old"))
        assertEquals("old", SharedComponentRefRules.resolveIngestedSha256(null, "old"))
        assertNull(SharedComponentRefRules.resolveIngestedSha256(null, null))
        // Blank incoming is non-null and is normalized as-is, matching the original elvis chain.
        assertEquals("", SharedComponentRefRules.resolveIngestedSha256("", "old"))
    }

    @Test
    fun withMaterializedRefAddsModelAndUpdatesSizeWithoutTouchingMetadata() {
        val original = record(
            refs = setOf("model_a"),
            modes = mapOf("model_a" to LinkMode.HARD_LINK),
        )

        val updated = SharedComponentRefRules.withMaterializedRef(
            record = original,
            sizeBytes = 250L,
            modelId = "model_b",
            mode = LinkMode.COPY,
        )

        assertEquals(250L, updated.sizeBytes)
        assertEquals(setOf("model_a", "model_b"), updated.refModelIds)
        assertEquals(
            mapOf("model_a" to LinkMode.HARD_LINK, "model_b" to LinkMode.COPY),
            updated.linkModes,
        )
        assertEquals(original.sharedKey, updated.sharedKey)
        assertEquals(original.fileName, updated.fileName)
        assertEquals(original.sourceRemote, updated.sourceRemote)
        assertEquals(original.sha256, updated.sha256)
    }

    @Test
    fun withMaterializedRefOverwritesExistingModelMode() {
        val original = record(
            refs = setOf("model_a"),
            modes = mapOf("model_a" to LinkMode.HARD_LINK),
        )

        val updated = SharedComponentRefRules.withMaterializedRef(
            record = original,
            sizeBytes = 100L,
            modelId = "model_a",
            mode = LinkMode.SYMLINK,
        )

        assertEquals(setOf("model_a"), updated.refModelIds)
        assertEquals(mapOf("model_a" to LinkMode.SYMLINK), updated.linkModes)
    }

    @Test
    fun releaseRefReturnsUnchangedWhenModelIsNotReferenced() {
        val original = record(
            refs = setOf("model_a"),
            modes = mapOf("model_a" to LinkMode.HARD_LINK),
        )

        assertEquals(SharedRefRelease.Unchanged, SharedComponentRefRules.releaseRef(original, "model_b"))
        assertEquals(SharedRefRelease.Unchanged, SharedComponentRefRules.releaseRef(record(), "model_a"))
    }

    @Test
    fun releaseRefRetainsBlobWhileOtherModelsStillReferenceIt() {
        val original = record(
            refs = setOf("model_a", "model_b"),
            modes = mapOf("model_a" to LinkMode.HARD_LINK, "model_b" to LinkMode.SYMLINK),
        )

        val release = SharedComponentRefRules.releaseRef(original, "model_a")

        assertTrue(release is SharedRefRelease.Retained)
        val updated = (release as SharedRefRelease.Retained).record
        assertEquals(setOf("model_b"), updated.refModelIds)
        assertEquals(mapOf("model_b" to LinkMode.SYMLINK), updated.linkModes)
        assertEquals(original.sharedKey, updated.sharedKey)
        assertEquals(original.sizeBytes, updated.sizeBytes)
        assertEquals(original.sha256, updated.sha256)
    }

    @Test
    fun releaseRefReclaimsWhenLastReferenceIsRemoved() {
        val withMode = record(
            refs = setOf("model_a"),
            modes = mapOf("model_a" to LinkMode.COPY),
        )
        val withoutMode = record(refs = setOf("model_a"))

        assertEquals(SharedRefRelease.Reclaimed, SharedComponentRefRules.releaseRef(withMode, "model_a"))
        assertEquals(SharedRefRelease.Reclaimed, SharedComponentRefRules.releaseRef(withoutMode, "model_a"))
    }

    @Test
    fun releaseRefRetainsEvenWhenRemovedModelHadNoLinkModeEntry() {
        val withoutModeForLeavingModel = record(
            refs = setOf("model_a", "model_b"),
            modes = mapOf("model_a" to LinkMode.HARD_LINK),
        )

        val release = SharedComponentRefRules.releaseRef(withoutModeForLeavingModel, "model_b")

        assertTrue(release is SharedRefRelease.Retained)
        val updated = (release as SharedRefRelease.Retained).record
        assertEquals(setOf("model_a"), updated.refModelIds)
        assertEquals(mapOf("model_a" to LinkMode.HARD_LINK), updated.linkModes)
        assertEquals(withoutModeForLeavingModel.sharedKey, updated.sharedKey)
        assertEquals(withoutModeForLeavingModel.sizeBytes, updated.sizeBytes)
    }

    @Test
    fun renameRefMovesReferenceAndTransfersItsLinkMode() {
        val original = record(
            refs = setOf("custom_old", "other"),
            modes = mapOf("custom_old" to LinkMode.HARD_LINK, "other" to LinkMode.COPY),
        )

        val renamed = SharedComponentRefRules.renameRef(original, "custom_old", "custom_new")

        assertEquals(setOf("custom_new", "other"), renamed!!.refModelIds)
        assertEquals(mapOf("custom_new" to LinkMode.HARD_LINK, "other" to LinkMode.COPY), renamed.linkModes)
        assertEquals(original.sharedKey, renamed.sharedKey)
        assertEquals(original.sha256, renamed.sha256)
    }

    @Test
    fun renameRefReturnsNullWhenOldModelIsMissing() {
        val original = record(
            refs = setOf("other"),
            modes = mapOf("other" to LinkMode.COPY),
        )

        assertNull(SharedComponentRefRules.renameRef(original, "custom_old", "custom_new"))
    }

    @Test
    fun renameRefWhenTargetAlreadyExistsKeepsOneRefAndTransfersMode() {
        val withOldMode = record(
            refs = setOf("custom_old", "custom_new"),
            modes = mapOf("custom_old" to LinkMode.SYMLINK, "custom_new" to LinkMode.COPY),
        )
        val renamedWithMode = SharedComponentRefRules.renameRef(withOldMode, "custom_old", "custom_new")!!

        assertEquals(setOf("custom_new"), renamedWithMode.refModelIds)
        assertEquals(mapOf("custom_new" to LinkMode.SYMLINK), renamedWithMode.linkModes)

        val withoutOldMode = record(
            refs = setOf("custom_old", "custom_new"),
            modes = mapOf("custom_new" to LinkMode.COPY),
        )
        val renamedWithoutMode = SharedComponentRefRules.renameRef(withoutOldMode, "custom_old", "custom_new")!!

        assertEquals(setOf("custom_new"), renamedWithoutMode.refModelIds)
        assertEquals(mapOf("custom_new" to LinkMode.COPY), renamedWithoutMode.linkModes)
    }

    @Test
    fun linkedRefCountOnlyCountsNativeLinkModesForReferencedModels() {
        val original = record(
            refs = setOf("hard", "sym", "copy", "missing"),
            modes = mapOf(
                "hard" to LinkMode.HARD_LINK,
                "sym" to LinkMode.SYMLINK,
                "copy" to LinkMode.COPY,
                "stale" to LinkMode.HARD_LINK,
            ),
        )

        assertEquals(2, SharedComponentRefRules.linkedRefCount(original))
        assertEquals(0, SharedComponentRefRules.linkedRefCount(record()))
    }

    @Test
    fun savedBytesForMultipliesExtraLinkedCopies() {
        val threeLinked = record(
            refs = setOf("a", "b", "c", "copy"),
            modes = mapOf(
                "a" to LinkMode.HARD_LINK,
                "b" to LinkMode.SYMLINK,
                "c" to LinkMode.SYMLINK,
                "copy" to LinkMode.COPY,
            ),
        )
        val twoLinked = record(
            refs = setOf("a", "b"),
            modes = mapOf("a" to LinkMode.HARD_LINK, "b" to LinkMode.HARD_LINK),
        )
        val oneLinked = record(
            refs = setOf("a", "copy"),
            modes = mapOf("a" to LinkMode.HARD_LINK, "copy" to LinkMode.COPY),
        )
        val noneLinked = record(refs = setOf("copy"), modes = mapOf("copy" to LinkMode.COPY))

        assertEquals(2000L, SharedComponentRefRules.savedBytesFor(threeLinked, 1000L))
        assertEquals(1000L, SharedComponentRefRules.savedBytesFor(twoLinked, 1000L))
        assertEquals(0L, SharedComponentRefRules.savedBytesFor(oneLinked, 1000L))
        assertEquals(0L, SharedComponentRefRules.savedBytesFor(noneLinked, 1000L))
        assertEquals(0L, SharedComponentRefRules.savedBytesFor(threeLinked, 0L))
    }

    @Test
    fun aggregateStorageStatsSumsPhysicalBytesAndEstimatedSavings() {
        val hardLinkedPair = record(
            refs = setOf("m1", "m2"),
            modes = mapOf("m1" to LinkMode.HARD_LINK, "m2" to LinkMode.SYMLINK),
        )
        val sharedWithCopy = record(
            refs = setOf("m1", "m2"),
            modes = mapOf("m1" to LinkMode.HARD_LINK, "m2" to LinkMode.COPY),
        )
        val tripleLinked = record(
            refs = setOf("m1", "m2", "m3"),
            modes = mapOf(
                "m1" to LinkMode.HARD_LINK,
                "m2" to LinkMode.SYMLINK,
                "m3" to LinkMode.HARD_LINK,
            ),
        )

        val stats = SharedComponentRefRules.aggregateStorageStats(
            listOf(
                SharedBlobUsage(hardLinkedPair, 100L),
                SharedBlobUsage(sharedWithCopy, 300L),
                SharedBlobUsage(tripleLinked, 500L),
            ),
        )

        assertEquals(3, stats.blobCount)
        assertEquals(900L, stats.physicalBytes)
        assertEquals(1100L, stats.estimatedSavedBytes)
        assertEquals(SharedStoreStats(), SharedComponentRefRules.aggregateStorageStats(emptyList()))
    }
}
