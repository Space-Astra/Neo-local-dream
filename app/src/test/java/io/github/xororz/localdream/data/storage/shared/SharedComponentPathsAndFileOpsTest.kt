package io.github.xororz.localdream.data.storage.shared

import io.github.xororz.localdream.data.storage.LinkMode
import io.github.xororz.localdream.data.storage.LinkStrategy
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SharedComponentPathsAndFileOpsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun record(sharedKey: String, fileName: String) = SharedBlobRecord(
        sharedKey = sharedKey,
        fileName = fileName,
        sizeBytes = 1L,
        sourceRemote = "repo/file",
    )

    private class FailingRenameFile(private val backing: File) : File(backing.absolutePath) {
        override fun renameTo(dest: File): Boolean = false
    }

    @Test
    fun blobFileAndKeyDirResolveUnderRootUsingValidatedSegments() {
        val root = tempFolder.newFolder("shared_blobs")

        val blob = SharedComponentPaths.blobFile(root, "vae_qwen_image_2_1", "vae.safetensors")
        val keyDir = SharedComponentPaths.keyDir(root, "vae_qwen_image_2_1")

        assertEquals(File(File(root, "vae_qwen_image_2_1"), "vae.safetensors"), blob)
        assertEquals(File(root, "vae_qwen_image_2_1"), keyDir)
        assertEquals(blob.parentFile, keyDir)
        assertEquals(keyDir, SharedComponentPaths.blobFile(root, "vae_qwen_image_2_1", "vae.safetensors").parentFile)
    }

    @Test
    fun blobFileRejectsInvalidSharedKeysWithOriginalMessages() {
        val root = tempFolder.newFolder("shared_keys")
        val invalidKeys = listOf("", "../escape", "UPPER", "a/b", "a\\b", "a..b", "-leading", "key with space")

        for (key in invalidKeys) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                SharedComponentPaths.blobFile(root, key, "file.bin")
            }
            assertEquals("Invalid sharedKey: $key", error.message)
        }
    }

    @Test
    fun blobFileRejectsInvalidFileNamesWithOriginalMessages() {
        val root = tempFolder.newFolder("shared_files")
        val invalidNames = listOf("", ".", "..", "a/b", "a\\b", "a..b", ".hidden", "bad name", "-leading")

        for (name in invalidNames) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                SharedComponentPaths.blobFile(root, "vae_qwen_image_2_1", name)
            }
            assertEquals("Invalid fileName: $name", error.message)
        }
        assertEquals(
            File(File(root, "tok_qwen3_vl_4b"), "tokenizer-1_2.json"),
            SharedComponentPaths.blobFile(root, "tok_qwen3_vl_4b", "tokenizer-1_2.json"),
        )
    }

    @Test
    fun blobFileOrNullReturnsNullOnlyForInvalidRecordSegments() {
        val root = tempFolder.newFolder("shared_lookup")

        assertNull(SharedComponentPaths.blobFileOrNull(root, record("../escape", "file.bin")))
        assertNull(SharedComponentPaths.blobFileOrNull(root, record("vae_qwen_image_2_1", "a/b.bin")))
        assertEquals(
            File(File(root, "vae_qwen_image_2_1"), "file.bin"),
            SharedComponentPaths.blobFileOrNull(root, record("vae_qwen_image_2_1", "file.bin")),
        )
    }

    @Test
    fun isNonEmptyFileDistinguishesMissingEmptyAndPopulatedPaths() {
        val missing = File(tempFolder.root, "missing.bin")
        val empty = tempFolder.newFile("empty.bin")
        val populated = tempFolder.newFile("populated.bin").apply { writeBytes(byteArrayOf(1)) }
        val directory = tempFolder.newFolder("directory")

        assertFalse(SharedComponentFileOps.isNonEmptyFile(missing))
        assertFalse(SharedComponentFileOps.isNonEmptyFile(empty))
        assertFalse(SharedComponentFileOps.isNonEmptyFile(directory))
        assertTrue(SharedComponentFileOps.isNonEmptyFile(populated))
    }

    @Test
    fun moveReplacingMovesSourceContentOntoTarget() {
        val source = tempFolder.newFile("source.bin").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val target = File(tempFolder.root, "target.bin")

        SharedComponentFileOps.moveReplacing(source, target)

        assertTrue(target.isFile)
        assertEquals(listOf<Byte>(1, 2, 3, 4), target.readBytes().toList())
        assertFalse(source.exists())
    }

    @Test
    fun moveReplacingFallsBackToCopyWhenRenameFails() {
        val backing = tempFolder.newFile("backing.bin").apply { writeText("fallback-payload") }
        val source = FailingRenameFile(backing)
        val target = File(tempFolder.root, "copied-target.bin")

        SharedComponentFileOps.moveReplacing(source, target)

        assertTrue(target.isFile)
        assertEquals("fallback-payload", target.readText())
        assertFalse(backing.exists())
    }

    @Test
    fun materializeCopiesWhenLinksAreDisallowedUnsupportedOrDidNotCreateTarget() {
        val blob = tempFolder.newFile("blob.bin").apply { writeText("shared-payload") }
        var linkInvoked = false
        val failingLink = LinkStrategy { _, _ ->
            linkInvoked = true
            null
        }

        val copyTarget = File(File(tempFolder.root, "model_copy"), "component.bin")
        val copyMode = SharedComponentFileOps.materialize(blob, copyTarget, allowLink = false, linkStrategy = failingLink)
        assertEquals(LinkMode.COPY, copyMode)
        assertFalse(linkInvoked)
        assertEquals("shared-payload", copyTarget.readText())
        assertFalse(File(copyTarget.parentFile, "${copyTarget.name}.copytmp").exists())

        val unsupportedTarget = File(File(tempFolder.root, "model_unsupported"), "component.bin")
        val unsupportedMode = SharedComponentFileOps.materialize(
            blob,
            unsupportedTarget,
            allowLink = true,
            linkStrategy = failingLink,
        )
        assertEquals(LinkMode.COPY, unsupportedMode)
        assertTrue(linkInvoked)
        assertEquals("shared-payload", unsupportedTarget.readText())

        val ghostLink = LinkStrategy { _, _ -> LinkMode.SYMLINK }
        val ghostTarget = File(File(tempFolder.root, "model_ghost"), "component.bin")
        assertEquals(
            LinkMode.COPY,
            SharedComponentFileOps.materialize(blob, ghostTarget, allowLink = true, linkStrategy = ghostLink),
        )
        assertEquals("shared-payload", ghostTarget.readText())
    }

    @Test
    fun materializeUsesLinkWhenStrategyCreatesTargetAndOverwritesExistingTarget() {
        val blob = tempFolder.newFile("blob_link.bin").apply { writeText("new-bytes") }
        var strategyCalls = 0
        val linkStrategy = LinkStrategy { source, target ->
            strategyCalls++
            source.copyTo(target, overwrite = true)
            LinkMode.HARD_LINK
        }
        val target = File(tempFolder.newFolder("model_link"), "component.bin").apply { writeText("old-bytes") }

        val mode = SharedComponentFileOps.materialize(blob, target, allowLink = true, linkStrategy = linkStrategy)

        assertEquals(LinkMode.HARD_LINK, mode)
        assertEquals(1, strategyCalls)
        assertEquals("new-bytes", target.readText())
        assertEquals("new-bytes", blob.readText())
    }

    @Test
    fun materializeDeletesTempFileAndWrapsCopyFailureInIOException() {
        val missingBlob = File(tempFolder.root, "missing-blob.bin")
        val parent = tempFolder.newFolder("model_failure")
        val target = File(parent, "component.bin")
        val tmp = File(parent, "${target.name}.copytmp")

        val error = assertThrows(IOException::class.java) {
            SharedComponentFileOps.materialize(
                missingBlob,
                target,
                allowLink = false,
                linkStrategy = LinkStrategy { _, _ -> null },
            )
        }

        assertEquals("Failed to materialize shared component missing-blob.bin", error.message)
        assertNotNull(error.cause)
        assertFalse(tmp.exists())
        assertFalse(target.exists())
    }
}
