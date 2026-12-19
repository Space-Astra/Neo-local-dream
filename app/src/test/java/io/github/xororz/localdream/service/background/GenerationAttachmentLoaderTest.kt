package io.github.xororz.localdream.service.background

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GenerationAttachmentLoaderTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun request(
        ultrafix: Boolean = false,
        hasImage: Boolean = false,
        hasMask: Boolean = false,
        hasReferenceImages: Boolean = false,
    ): GenerationRequest = GenerationRequest(
        prompt = "cat",
        negativePrompt = "",
        steps = 28,
        cfg = 7f,
        seed = null,
        width = 512,
        height = 512,
        effectiveWidth = 512,
        effectiveHeight = 512,
        denoiseStrength = 0.6f,
        useOpenCl = false,
        scheduler = "dpm",
        aspectRatio = "1:1",
        ultrafix = ultrafix,
        ultrafixTileSize = 512,
        backendHost = "localhost:8081",
        hasImage = hasImage,
        hasMask = hasMask,
        hasReferenceImages = hasReferenceImages,
    )

    private fun loader(
        errors: MutableList<Pair<String, Exception?>>? = null,
        warnings: MutableList<String>? = null,
    ): GenerationAttachmentLoader = GenerationAttachmentLoader(
        files = DirectoryGenerationTextFiles(tempFolder.root),
        onError = { message, error -> errors?.add(message to error) },
        onWarning = { message -> warnings?.add(message) },
    )

    @Test
    fun loadReturnsMissingWhenNoAttachmentFlagsAreSet() {
        File(tempFolder.root, "tmp.txt").writeText("unused")
        File(tempFolder.root, "mask.txt").writeText("unused")
        File(tempFolder.root, "dit_references.json").writeText("[]")

        val attachments = loader().load(request())

        assertNull(attachments.image)
        assertNull(attachments.mask)
        assertNull(attachments.referenceImages)
    }

    @Test
    fun loadReadsUltrafixFileAndIgnoresTmpImage() {
        File(tempFolder.root, "ultrafix.txt").writeText("ultra-base")
        File(tempFolder.root, "tmp.txt").writeText("img2img-base")

        val ultrafix = loader().load(request(ultrafix = true, hasImage = true))
        assertEquals("ultra-base", ultrafix.image)

        File(tempFolder.root, "ultrafix.txt").delete()
        val missingUltrafix = loader().load(request(ultrafix = true, hasImage = true))
        assertNull(missingUltrafix.image)
    }

    @Test
    fun loadReadsTmpImageOnlyWhenRequestedAndNotUltrafix() {
        File(tempFolder.root, "tmp.txt").writeText("img2img-base")

        val loaded = loader().load(request(hasImage = true))
        assertEquals("img2img-base", loaded.image)

        val skipped = loader().load(request(hasImage = false))
        assertNull(skipped.image)
    }

    @Test
    fun loadReadsMaskOrWarnsWhenMissing() {
        val warnings = mutableListOf<String>()
        val missing = loader(warnings = warnings).load(request(hasMask = true))
        assertNull(missing.mask)
        assertEquals(listOf("has_mask is true but mask.txt not found"), warnings)

        File(tempFolder.root, "mask.txt").writeText("mask-data")
        val presentWarnings = mutableListOf<String>()
        val present = loader(warnings = presentWarnings).load(request(hasMask = true))
        assertEquals("mask-data", present.mask)
        assertTrue(presentWarnings.isEmpty())

        val disabled = loader(warnings = presentWarnings).load(request(hasMask = false))
        assertNull(disabled.mask)
        assertTrue(presentWarnings.isEmpty())
    }

    @Test
    fun loadParsesReferencesOrReturnsNullWhenMissing() {
        val missing = loader().load(request(hasReferenceImages = true))
        assertNull(missing.referenceImages)

        File(tempFolder.root, "dit_references.json").writeText("[{\"path\":\"a.png\"},{\"path\":\"b.png\"}]")
        val loaded = loader().load(request(hasReferenceImages = true))
        assertNotNull(loaded.referenceImages)
        assertEquals(2, loaded.referenceImages?.length())
        assertEquals("a.png", loaded.referenceImages?.getJSONObject(0)?.getString("path"))
    }

    @Test
    fun loadReportsReadAndParseErrorsAndReturnsNull() {
        File(tempFolder.root, "dit_references.json").writeText("{not-json")
        val errors = mutableListOf<Pair<String, Exception?>>()
        val invalidRefs = loader(errors = errors).load(request(hasReferenceImages = true))
        assertNull(invalidRefs.referenceImages)
        assertEquals(listOf("Failed to read DiT reference images"), errors.map { it.first })
        assertTrue(errors.single().second is Exception)

        val failingFiles = object : GenerationTextFiles {
            override fun readText(fileName: String): String? = throw IOException("boom:$fileName")
        }
        val failures = mutableListOf<Pair<String, Exception?>>()
        val failingLoader = GenerationAttachmentLoader(
            files = failingFiles,
            onError = { message, error -> failures += message to error },
        )
        val attachments = failingLoader.load(
            request(ultrafix = true, hasMask = true, hasReferenceImages = true),
        )
        assertNull(attachments.image)
        assertNull(attachments.mask)
        assertNull(attachments.referenceImages)
        assertEquals(
            listOf(
                "Failed to read ultrafix image data",
                "Failed to read mask data",
                "Failed to read DiT reference images",
            ),
            failures.map { it.first },
        )
        assertEquals(
            listOf("boom:ultrafix.txt", "boom:mask.txt", "boom:dit_references.json"),
            failures.map { it.second?.message },
        )
    }
}
