package io.github.xororz.localdream.data.model

import java.io.File

object ModelPackageRules {
    fun isModelDownloaded(modelDir: File, isCustom: Boolean = false): Boolean {
        if (isCustom) {
            return true
        }
        if (!modelDir.exists() || !modelDir.isDirectory) {
            return false
        }
        val files = modelDir.listFiles()
        return files != null && files.isNotEmpty()
    }

    fun markerFileName(ditKind: String): String = when (ditKind) {
        "zimage" -> "ZIMAGE"
        "klein" -> "KLEIN"
        "qwen21" -> "QWEN_IMAGE_2_1"
        "krea2turbo" -> "KREA_2_TURBO"
        else -> ""
    }

    fun packageLocalName(entry: String): String {
        val remote = entry.substringBefore('|')
        return entry.substringAfter('|', remote.substringAfterLast('/'))
    }

    fun allPackageFilesPresent(modelDir: File, packageFiles: List<String>): Boolean {
        if (packageFiles.isEmpty()) return false
        return packageFiles.all { entry ->
            File(modelDir, packageLocalName(entry)).let { it.isFile && it.length() > 0L }
        }
    }

    fun isDitPackageDownloaded(
        modelDir: File,
        ditKind: String,
        packageFiles: List<String>,
        variantPackageFiles: List<List<String>> = emptyList(),
    ): Boolean {
        val marker = markerFileName(ditKind)
        if (marker.isEmpty() || !File(modelDir, marker).isFile) return false
        if (allPackageFilesPresent(modelDir, packageFiles)) return true
        return variantPackageFiles.any { files -> allPackageFilesPresent(modelDir, files) }
    }
}
