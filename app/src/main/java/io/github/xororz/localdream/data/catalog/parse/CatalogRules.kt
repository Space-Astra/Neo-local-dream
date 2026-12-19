package io.github.xororz.localdream.data.catalog.parse

import java.net.URI
import java.util.Locale

internal object CatalogRules {
    const val SUPPORTED_SCHEMA_VERSION = 1
    const val MAX_REMOTE_PAYLOAD_BYTES = 2 * 1024 * 1024

    val VALID_MODEL_BACKENDS = setOf(
        "sd15cpu",
        "sd15npu",
        "sdxl",
        "sdxlmnn",
        "anima",
        "zimage",
        "klein",
        "qwen21",
        "krea2turbo",
    )

    val DIT_BACKENDS = setOf("zimage", "klein", "qwen21", "krea2turbo")

    val VALID_MARKERS = setOf(
        "finished",
        "npucustom",
        "SDXL",
        "ANIMA",
        "ZIMAGE",
        "KLEIN",
        "QWEN_IMAGE_2_1",
        "KREA_2_TURBO",
    )

    val VALID_UPSCALER_FILES = setOf("upscaler.bin", "upscaler.mnn")

    private val VALID_SCHEDULERS = setOf(
        "dpm",
        "dpm_karras",
        "dpm_sde",
        "dpm_sde_karras",
        "euler",
        "euler_karras",
        "euler_a",
        "euler_a_karras",
        "lcm",
    )

    private val ID_REGEX = Regex("""^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$""")
    private val FILE_NAME_REGEX = Regex("""^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$""")
    private val SHARED_KEY_REGEX = Regex("""^[a-z0-9][a-z0-9._-]{0,63}$""")
    private val SHA256_REGEX = Regex("""^[0-9a-fA-F]{64}$""")
    private val PLACEHOLDER_REGEX = Regex("""\{([^}]+)\}""")

    fun isSafeRemoteFeedUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.code < 0x20 }) return false
        return runCatching {
            val uri = URI(trimmed)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun isValidId(id: String): Boolean = id.isNotEmpty() &&
        !id.contains("..") &&
        ID_REGEX.matches(id)

    fun isValidLocalFileName(name: String): Boolean = name.isNotEmpty() &&
        name != "." &&
        name != ".." &&
        !name.contains("..") &&
        !name.contains('/') &&
        !name.contains('\\') &&
        FILE_NAME_REGEX.matches(name)

    fun isValidRelativeRemotePath(path: String, allowChipsetPlaceholder: Boolean): Boolean {
        if (path.isBlank()) return false
        if (path.any { it.isWhitespace() || it.code < 0x20 }) return false
        if (path.contains("://") || path.startsWith("/") || path.contains('\\')) return false
        if (path.contains('?') || path.contains('#')) return false

        val placeholders = PLACEHOLDER_REGEX.findAll(path).map { it.groupValues[1] }.toList()
        if (placeholders.isNotEmpty()) {
            if (!allowChipsetPlaceholder || placeholders.any { it != "chipset" }) return false
        }
        val stripped = path.replace("{chipset}", "min")
        if (stripped.contains('{') || stripped.contains('}')) return false

        val segments = stripped.split('/')
        if (segments.size < 2) return false
        return segments.all { seg ->
            seg.isNotEmpty() && seg != "." && seg != ".." && !seg.contains("..")
        }
    }

    fun isValidSharedKey(key: String?): Boolean = key == null ||
        (!key.contains("..") && SHARED_KEY_REGEX.matches(key))

    fun isValidSha256(hash: String?): Boolean = hash == null || SHA256_REGEX.matches(hash)

    fun expandChipsetPlaceholder(path: String, chipsetSuffix: String): String {
        val safeSuffix = chipsetSuffix.takeIf { isValidLocalFileName(it) } ?: "min"
        return path.replace("{chipset}", safeSuffix)
    }

    fun normalizeWireValue(raw: String): String = raw.trim().lowercase(Locale.ROOT)

    fun normalizedSha256(hash: String?): String? = hash?.lowercase(Locale.ROOT)

    fun normalizedGenerationSize(value: Int): Int = value.coerceIn(256, 2048)

    fun normalizedApproximateSize(raw: String): String = raw.trim().ifEmpty { "1GB" }

    fun normalizedVariantLabel(label: String, key: String): String = label.trim().ifEmpty { key }

    fun sanitizeSteps(value: Float?): Float? = value?.coerceIn(1f, 50f)

    fun sanitizeCfg(value: Float?): Float? = value?.coerceIn(1f, 30f)

    fun sanitizeDenoiseStrength(value: Float?): Float? = value?.coerceIn(0f, 1f)

    fun sanitizeScheduler(value: String?): String? = value?.takeIf { it in VALID_SCHEDULERS }

    fun ditKindError(backendType: String, ditKind: String): String? = when {
        backendType in DIT_BACKENDS && ditKind != backendType ->
            "DiT backend '$backendType' must declare matching ditKind"

        backendType !in DIT_BACKENDS && ditKind.isNotEmpty() ->
            "Non-DiT backend '$backendType' must not declare ditKind"

        else -> null
    }

    fun markerFileError(markerFile: String): String? = if (markerFile.isNotEmpty() && markerFile !in VALID_MARKERS) {
        "Unsupported markerFile '$markerFile'"
    } else {
        null
    }

    fun modelSourcesError(
        backendType: String,
        hasVariants: Boolean,
        markerFile: String,
        fileUri: String,
    ): String? {
        if (backendType in DIT_BACKENDS) {
            if (!hasVariants) return "DiT model requires at least one variant"
            if (markerFile.isEmpty()) return "DiT model requires markerFile"
            return null
        }
        if (!hasVariants && !isValidRelativeRemotePath(fileUri, allowChipsetPlaceholder = true)) {
            return "Invalid fileUri '$fileUri'"
        }
        return null
    }
}
