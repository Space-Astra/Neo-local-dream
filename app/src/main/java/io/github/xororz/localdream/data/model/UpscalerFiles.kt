package io.github.xororz.localdream.data.model

import java.io.File

object UpscalerFiles {
    const val BIN_FILE_NAME = "upscaler.bin"
    const val MNN_FILE_NAME = "upscaler.mnn"
    const val CUSTOM_ID_PREFIX = "upscaler_custom_"

    private val invalidStemChars = Regex("""[^A-Za-z0-9._-]""")

    fun resolve(modelsDir: File, upscalerId: String): File? {
        val dir = File(modelsDir, upscalerId)
        val bin = File(dir, BIN_FILE_NAME)
        if (bin.isFile && bin.length() > 0L) return bin
        val mnn = File(dir, MNN_FILE_NAME)
        if (mnn.isFile && mnn.length() > 0L) return mnn
        return null
    }

    fun targetFileNameFor(rawName: String): String {
        val lower = rawName.lowercase()
        return when {
            lower.endsWith(".mnn") -> MNN_FILE_NAME
            lower.endsWith(".bin") -> BIN_FILE_NAME
            else -> throw IllegalArgumentException("Only .mnn or .bin upscaler files are supported")
        }
    }

    fun customStem(rawName: String, blankFallback: String): String = rawName.substringBeforeLast('.')
        .replace(invalidStemChars, "_")
        .trim('_')
        .ifBlank { blankFallback }

    fun uniqueCustomId(modelsDir: File, stem: String): String {
        var candidateId = CUSTOM_ID_PREFIX + stem
        var suffixIndex = 2
        while (File(modelsDir, candidateId).exists()) {
            candidateId = "${CUSTOM_ID_PREFIX}${stem}_$suffixIndex"
            suffixIndex++
        }
        return candidateId
    }

    fun customDisplayName(id: String): String = id.removePrefix(CUSTOM_ID_PREFIX).ifBlank { id }

    fun backendTag(fileName: String): String = if (fileName.endsWith(".mnn", ignoreCase = true)) "MNN (CPU/GPU)" else "QNN (NPU)"
}
