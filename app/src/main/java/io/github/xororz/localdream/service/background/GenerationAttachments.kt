package io.github.xororz.localdream.service.background

import java.io.File
import org.json.JSONArray

internal data class GenerationAttachments(
    val image: String?,
    val mask: String?,
    val referenceImages: JSONArray?,
)

internal interface GenerationTextFiles {
    /** Returns null when the file does not exist; throws when it cannot be read. */
    fun readText(fileName: String): String?
}

internal class DirectoryGenerationTextFiles(private val filesDir: File) : GenerationTextFiles {
    override fun readText(fileName: String): String? {
        val file = File(filesDir, fileName)
        return if (file.exists()) file.readText() else null
    }
}

internal class GenerationAttachmentLoader(
    private val files: GenerationTextFiles,
    private val parseReferences: (String) -> JSONArray = { JSONArray(it) },
    private val onError: (message: String, error: Exception?) -> Unit = { _, _ -> },
    private val onWarning: (message: String) -> Unit = {},
) {
    fun load(request: GenerationRequest): GenerationAttachments {
        val image = when {
            request.ultrafix -> readOptional("ultrafix.txt", "Failed to read ultrafix image data")
            request.hasImage -> readOptional("tmp.txt", "Failed to read image data")
            else -> null
        }
        val mask = if (request.hasMask) readMask() else null
        val referenceImages = if (request.hasReferenceImages) readReferences() else null
        return GenerationAttachments(
            image = image,
            mask = mask,
            referenceImages = referenceImages,
        )
    }

    private fun readOptional(fileName: String, errorMessage: String): String? = try {
        files.readText(fileName)
    } catch (e: Exception) {
        onError(errorMessage, e)
        null
    }

    private fun readMask(): String? = try {
        val text = files.readText("mask.txt")
        if (text == null) {
            onWarning("has_mask is true but mask.txt not found")
        }
        text
    } catch (e: Exception) {
        onError("Failed to read mask data", e)
        null
    }

    private fun readReferences(): JSONArray? = try {
        val text = files.readText("dit_references.json")
        if (text == null) null else parseReferences(text)
    } catch (e: Exception) {
        onError("Failed to read DiT reference images", e)
        null
    }
}
