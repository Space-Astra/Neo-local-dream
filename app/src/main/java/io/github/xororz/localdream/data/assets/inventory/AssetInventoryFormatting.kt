package io.github.xororz.localdream.data.assets.inventory

import java.util.Locale

internal object AssetInventoryFormatting {
    private val UNSAFE_FILE_NAME_CHARS = Regex("""[^\w.\- ()]""")
    private val BYTE_UNITS = arrayOf("B", "KB", "MB", "GB", "TB")

    fun sanitizeFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
        return base.replace(UNSAFE_FILE_NAME_CHARS, "_").ifBlank { "asset.safetensors" }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < BYTE_UNITS.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return if (unitIndex == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, BYTE_UNITS[unitIndex])
        }
    }
}
