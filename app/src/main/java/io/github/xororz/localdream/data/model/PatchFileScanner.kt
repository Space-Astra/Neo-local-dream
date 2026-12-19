package io.github.xororz.localdream.data.model

import java.io.File

object PatchFileScanner {
    private val squarePatchPattern = Regex("""^(\d+)\.patch$""")
    private val rectangularPatchPattern = Regex("""^(\d+)x(\d+)\.patch$""")

    fun parseResolution(fileName: String): Resolution? {
        squarePatchPattern.matchEntire(fileName)?.let { match ->
            val size = match.groupValues[1].toIntOrNull()
            if (size != null && size > 0) {
                return Resolution(size, size)
            }
        }
        rectangularPatchPattern.matchEntire(fileName)?.let { match ->
            val width = match.groupValues[1].toIntOrNull()
            val height = match.groupValues[2].toIntOrNull()
            if (width != null && height != null && width > 0 && height > 0) {
                return Resolution(width, height)
            }
        }
        return null
    }

    fun scan(modelDir: File): List<Resolution> {
        if (!modelDir.exists() || !modelDir.isDirectory) {
            return emptyList()
        }

        val resolutions = mutableListOf<Resolution>()
        modelDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            parseResolution(file.name)?.let { resolutions.add(it) }
        }
        return resolutions.distinct().sortedBy { it.width * it.height }
    }
}
