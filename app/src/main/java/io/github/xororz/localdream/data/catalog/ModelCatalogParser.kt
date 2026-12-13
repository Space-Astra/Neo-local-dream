package io.github.xororz.localdream.data.catalog

import io.github.xororz.localdream.data.ModelConfig
import java.net.URI
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure-Kotlin strict parser & security validator for built-in and remote
 * declarative model catalogs.
 *
 * Security invariants enforced before any entry enters runtime state or cache:
 * - Only [SUPPORTED_SCHEMA_VERSION] documents are accepted.
 * - `backendType` is strictly whitelisted against the native C++ `--type` enum.
 * - Model/upscaler IDs, local file names, and legacy cleanup names are restricted
 *   to single safe path segments (no `/`, `\`, or `..`).
 * - Remote paths must be relative repository paths (no URL scheme hijacking,
 *   no `..` traversal, no unknown template placeholders).
 * - Optional SHA-256 checksums must be valid 64-char hex strings.
 */
object ModelCatalogParser {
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

    fun parse(rawJson: String, isFromRemote: Boolean = false): Result<CatalogDocument> = runCatching {
        require(rawJson.toByteArray(Charsets.UTF_8).size <= MAX_REMOTE_PAYLOAD_BYTES) {
            "Catalog payload exceeds maximum allowed size"
        }
        val root = JSONObject(rawJson)
        val schemaVersion = root.optInt("schemaVersion", -1)
        require(schemaVersion == SUPPORTED_SCHEMA_VERSION) {
            "Unsupported catalog schemaVersion: $schemaVersion"
        }

        val catalogId = root.optString("catalogId", if (isFromRemote) "remote" else "builtin").trim()
        val updatedAt = root.optString("updatedAt", "").trim()

        val rejected = mutableListOf<CatalogRejection>()
        val models = mutableListOf<CatalogModelEntry>()
        val seenModelIds = mutableSetOf<String>()

        val modelsArray = root.optJSONArray("models") ?: JSONArray()
        for (i in 0 until modelsArray.length()) {
            val obj = modelsArray.optJSONObject(i)
            if (obj == null) {
                rejected += CatalogRejection("models[$i]", "Entry is not a JSON object")
                continue
            }
            val parsed = parseModelEntry(obj, isFromRemote, rejected)
            if (parsed != null) {
                if (seenModelIds.add(parsed.id)) {
                    models += parsed
                } else {
                    rejected += CatalogRejection(parsed.id, "Duplicate model id in catalog")
                }
            }
        }

        val upscalers = mutableListOf<CatalogUpscalerEntry>()
        val seenUpscalerIds = mutableSetOf<String>()
        val upscalersArray = root.optJSONArray("upscalers") ?: JSONArray()
        for (i in 0 until upscalersArray.length()) {
            val obj = upscalersArray.optJSONObject(i)
            if (obj == null) {
                rejected += CatalogRejection("upscalers[$i]", "Entry is not a JSON object")
                continue
            }
            val parsed = parseUpscalerEntry(obj, isFromRemote, rejected)
            if (parsed != null) {
                if (seenUpscalerIds.add(parsed.id)) {
                    upscalers += parsed
                } else {
                    rejected += CatalogRejection(parsed.id, "Duplicate upscaler id in catalog")
                }
            }
        }

        CatalogDocument(
            schemaVersion = schemaVersion,
            catalogId = catalogId,
            updatedAt = updatedAt,
            models = models,
            upscalers = upscalers,
            rejected = rejected,
        )
    }

    /**
     * Merges a validated [remote] catalog on top of [baseline].
     * Remote entries with matching IDs replace the baseline entry; new remote IDs
     * are appended after baseline entries while preserving baseline ordering.
     */
    fun merge(baseline: CatalogDocument, remote: CatalogDocument?): CatalogDocument {
        if (remote == null) return baseline

        val mergedModels = linkedMapOf<String, CatalogModelEntry>()
        baseline.models.forEach { mergedModels[it.id] = it }
        remote.models.forEach { mergedModels[it.id] = it }

        val mergedUpscalers = linkedMapOf<String, CatalogUpscalerEntry>()
        baseline.upscalers.forEach { mergedUpscalers[it.id] = it }
        remote.upscalers.forEach { mergedUpscalers[it.id] = it }

        return CatalogDocument(
            schemaVersion = baseline.schemaVersion,
            catalogId = "${baseline.catalogId}+${remote.catalogId}",
            updatedAt = remote.updatedAt.ifBlank { baseline.updatedAt },
            models = mergedModels.values.toList(),
            upscalers = mergedUpscalers.values.toList(),
            rejected = baseline.rejected + remote.rejected,
        )
    }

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

    private fun parseModelEntry(
        obj: JSONObject,
        isFromRemote: Boolean,
        rejected: MutableList<CatalogRejection>,
    ): CatalogModelEntry? {
        val id = obj.optString("id", "").trim()
        if (!isValidId(id)) {
            rejected += CatalogRejection(id.ifBlank { "<missing-id>" }, "Invalid model id")
            return null
        }

        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) {
            rejected += CatalogRejection(id, "Missing model name")
            return null
        }

        val backendType = obj.optString("backendType", "").trim().lowercase(Locale.ROOT)
        if (backendType !in VALID_MODEL_BACKENDS) {
            rejected += CatalogRejection(id, "Unsupported backendType '$backendType'")
            return null
        }

        val ditKind = obj.optString("ditKind", "").trim().lowercase(Locale.ROOT)
        if (backendType in DIT_BACKENDS) {
            if (ditKind != backendType) {
                rejected += CatalogRejection(id, "DiT backend '$backendType' must declare matching ditKind")
                return null
            }
        } else if (ditKind.isNotEmpty()) {
            rejected += CatalogRejection(id, "Non-DiT backend '$backendType' must not declare ditKind")
            return null
        }

        val socGateRaw = obj.optString("socGate", "none").trim().lowercase(Locale.ROOT)
        val socGate = SocGate.fromWire(socGateRaw)
        if (socGate == null) {
            rejected += CatalogRejection(id, "Unknown socGate '$socGateRaw'")
            return null
        }

        val markerFile = obj.optString("markerFile", "").trim()
        if (markerFile.isNotEmpty() && markerFile !in VALID_MARKERS) {
            rejected += CatalogRejection(id, "Unsupported markerFile '$markerFile'")
            return null
        }

        val legacyCleanup = mutableListOf<String>()
        val cleanupArray = obj.optJSONArray("legacyCleanupFiles")
        if (cleanupArray != null) {
            for (i in 0 until cleanupArray.length()) {
                val fileName = cleanupArray.optString(i, "").trim()
                if (!isValidLocalFileName(fileName)) {
                    rejected += CatalogRejection(id, "Unsafe legacyCleanupFiles entry '$fileName'")
                    return null
                }
                legacyCleanup += fileName
            }
        }

        val fileUri = obj.optString("fileUri", "").trim()
        val fileSha256 = obj.optStringOrNull("sha256")
        if (!isValidSha256(fileSha256)) {
            rejected += CatalogRejection(id, "Invalid sha256 checksum")
            return null
        }

        val variants = parseVariants(obj.optJSONObject("variants"), id, rejected) ?: return null

        if (backendType in DIT_BACKENDS) {
            if (variants.isEmpty()) {
                rejected += CatalogRejection(id, "DiT model requires at least one variant")
                return null
            }
            if (markerFile.isEmpty()) {
                rejected += CatalogRejection(id, "DiT model requires markerFile")
                return null
            }
        } else {
            if (variants.isEmpty() && !isValidRelativeRemotePath(fileUri, allowChipsetPlaceholder = true)) {
                rejected += CatalogRejection(id, "Invalid fileUri '$fileUri'")
                return null
            }
        }

        val generationSize = obj.optInt("generationSize", 512).coerceIn(256, 2048)
        val approximateSize = obj.optString("approximateSize", "1GB").trim().ifEmpty { "1GB" }
        val description = obj.optString("description", "").trim()
        val descriptionResKey = obj.optStringOrNull("descriptionResKey")
        val defaults = parseDefaults(obj.optJSONObject("defaults"))

        return CatalogModelEntry(
            id = id,
            name = name,
            description = description,
            descriptionResKey = descriptionResKey,
            backendType = backendType,
            ditKind = ditKind,
            generationSize = generationSize,
            approximateSize = approximateSize,
            socGate = socGate,
            fileUri = fileUri,
            fileSha256 = fileSha256?.lowercase(Locale.ROOT),
            markerFile = markerFile,
            legacyCleanupFiles = legacyCleanup,
            defaults = defaults,
            variants = variants,
            isFromRemote = isFromRemote,
        )
    }

    private fun parseVariants(
        variantsObj: JSONObject?,
        modelId: String,
        rejected: MutableList<CatalogRejection>,
    ): Map<String, CatalogVariant>? {
        if (variantsObj == null) return emptyMap()
        val result = linkedMapOf<String, CatalogVariant>()
        val keys = variantsObj.keys()
        while (keys.hasNext()) {
            val key = keys.next().trim()
            if (!isValidId(key)) {
                rejected += CatalogRejection(modelId, "Invalid variant key '$key'")
                return null
            }
            val vObj = variantsObj.optJSONObject(key)
            if (vObj == null) {
                rejected += CatalogRejection(modelId, "Variant '$key' is not a JSON object")
                return null
            }
            val filesArr = vObj.optJSONArray("files")
            if (filesArr == null || filesArr.length() == 0) {
                rejected += CatalogRejection(modelId, "Variant '$key' has no files")
                return null
            }
            val files = mutableListOf<CatalogComponent>()
            val seenLocals = mutableSetOf<String>()
            for (i in 0 until filesArr.length()) {
                val fObj = filesArr.optJSONObject(i)
                if (fObj == null) {
                    rejected += CatalogRejection(modelId, "Variant '$key' file[$i] is not a JSON object")
                    return null
                }
                val remote = fObj.optString("remote", "").trim()
                val local = fObj.optString("local", "").trim()
                val sharedKey = fObj.optStringOrNull("sharedKey")
                val sha256 = fObj.optStringOrNull("sha256")
                if (!isValidRelativeRemotePath(remote, allowChipsetPlaceholder = false)) {
                    rejected += CatalogRejection(modelId, "Unsafe remote path '$remote' in variant '$key'")
                    return null
                }
                if (!isValidLocalFileName(local)) {
                    rejected += CatalogRejection(modelId, "Unsafe local file '$local' in variant '$key'")
                    return null
                }
                if (!seenLocals.add(local)) {
                    rejected += CatalogRejection(modelId, "Duplicate local file '$local' in variant '$key'")
                    return null
                }
                if (!isValidSharedKey(sharedKey)) {
                    rejected += CatalogRejection(modelId, "Invalid sharedKey '$sharedKey' in variant '$key'")
                    return null
                }
                if (!isValidSha256(sha256)) {
                    rejected += CatalogRejection(modelId, "Invalid sha256 in variant '$key'")
                    return null
                }
                files += CatalogComponent(
                    remote = remote,
                    local = local,
                    sharedKey = sharedKey,
                    sha256 = sha256?.lowercase(Locale.ROOT),
                )
            }
            result[key] = CatalogVariant(
                key = key,
                label = vObj.optString("label", key).trim().ifEmpty { key },
                approximateSize = vObj.optStringOrNull("approximateSize"),
                files = files,
            )
        }
        return result
    }

    private fun parseUpscalerEntry(
        obj: JSONObject,
        isFromRemote: Boolean,
        rejected: MutableList<CatalogRejection>,
    ): CatalogUpscalerEntry? {
        val id = obj.optString("id", "").trim()
        if (!isValidId(id)) {
            rejected += CatalogRejection(id.ifBlank { "<missing-upscaler-id>" }, "Invalid upscaler id")
            return null
        }
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) {
            rejected += CatalogRejection(id, "Missing upscaler name")
            return null
        }
        val backendType = obj.optString("backendType", "upscaler").trim().lowercase(Locale.ROOT)
        if (backendType != "upscaler") {
            rejected += CatalogRejection(id, "Unsupported upscaler backendType '$backendType'")
            return null
        }
        val fileUri = obj.optString("fileUri", "").trim()
        if (!isValidRelativeRemotePath(fileUri, allowChipsetPlaceholder = true)) {
            rejected += CatalogRejection(id, "Invalid upscaler fileUri '$fileUri'")
            return null
        }
        val fileName = obj.optString("fileName", "upscaler.bin").trim()
        if (fileName !in VALID_UPSCALER_FILES) {
            rejected += CatalogRejection(id, "Unsupported upscaler fileName '$fileName'")
            return null
        }
        val sha256 = obj.optStringOrNull("sha256")
        if (!isValidSha256(sha256)) {
            rejected += CatalogRejection(id, "Invalid upscaler sha256")
            return null
        }
        return CatalogUpscalerEntry(
            id = id,
            name = name,
            nameResKey = obj.optStringOrNull("nameResKey"),
            description = obj.optString("description", "").trim(),
            descriptionResKey = obj.optStringOrNull("descriptionResKey"),
            backendType = backendType,
            fileUri = fileUri,
            fileName = fileName,
            sha256 = sha256?.lowercase(Locale.ROOT),
            isFromRemote = isFromRemote,
        )
    }

    private fun parseDefaults(obj: JSONObject?): ModelConfig {
        if (obj == null) return ModelConfig()
        val prompt = obj.optStringOrNullRaw("prompt")
        val negativePrompt = obj.optStringOrNullRaw("negativePrompt")
        val steps = obj.optFloatOrNull("steps")?.coerceIn(1f, 50f)
        val cfg = obj.optFloatOrNull("cfg")?.coerceIn(1f, 30f)
        val scheduler = obj.optStringOrNull("scheduler")?.takeIf { it in VALID_SCHEDULERS }
        val denoiseStrength = obj.optFloatOrNull("denoiseStrength")?.coerceIn(0f, 1f)
        return ModelConfig(
            prompt = prompt,
            negativePrompt = negativePrompt,
            steps = steps,
            cfg = cfg,
            scheduler = scheduler,
            denoiseStrength = denoiseStrength,
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? = if (has(key) && !isNull(key)) {
        optString(key).trim().takeIf { it.isNotEmpty() }
    } else {
        null
    }

    // Allows intentional empty string (e.g. negativePrompt = "" for DiT models).
    private fun JSONObject.optStringOrNullRaw(key: String): String? = if (has(key) && !isNull(key)) {
        optString(key)
    } else {
        null
    }

    private fun JSONObject.optFloatOrNull(key: String): Float? {
        if (!has(key) || isNull(key)) return null
        val value = optDouble(key)
        return if (value.isNaN()) null else value.toFloat()
    }
}
