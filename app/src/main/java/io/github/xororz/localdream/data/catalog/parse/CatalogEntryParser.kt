package io.github.xororz.localdream.data.catalog.parse

import io.github.xororz.localdream.data.catalog.CatalogComponent
import io.github.xororz.localdream.data.catalog.CatalogModelEntry
import io.github.xororz.localdream.data.catalog.CatalogRejection
import io.github.xororz.localdream.data.catalog.CatalogUpscalerEntry
import io.github.xororz.localdream.data.catalog.CatalogVariant
import io.github.xororz.localdream.data.catalog.SocGate
import org.json.JSONObject

internal object CatalogEntryParser {
    fun parseModelEntry(
        obj: JSONObject,
        isFromRemote: Boolean,
        rejected: MutableList<CatalogRejection>,
    ): CatalogModelEntry? {
        val id = obj.optString("id", "").trim()
        if (!CatalogRules.isValidId(id)) {
            rejected += CatalogRejection(id.ifBlank { "<missing-id>" }, "Invalid model id")
            return null
        }

        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) {
            rejected += CatalogRejection(id, "Missing model name")
            return null
        }

        val backendType = CatalogRules.normalizeWireValue(obj.optString("backendType", ""))
        if (backendType !in CatalogRules.VALID_MODEL_BACKENDS) {
            rejected += CatalogRejection(id, "Unsupported backendType '$backendType'")
            return null
        }

        val ditKind = CatalogRules.normalizeWireValue(obj.optString("ditKind", ""))
        CatalogRules.ditKindError(backendType, ditKind)?.let { reason ->
            rejected += CatalogRejection(id, reason)
            return null
        }

        val socGateRaw = CatalogRules.normalizeWireValue(obj.optString("socGate", "none"))
        val socGate = SocGate.fromWire(socGateRaw)
        if (socGate == null) {
            rejected += CatalogRejection(id, "Unknown socGate '$socGateRaw'")
            return null
        }

        val markerFile = obj.optString("markerFile", "").trim()
        CatalogRules.markerFileError(markerFile)?.let { reason ->
            rejected += CatalogRejection(id, reason)
            return null
        }

        val legacyCleanup = mutableListOf<String>()
        val cleanupArray = obj.optJSONArray("legacyCleanupFiles")
        if (cleanupArray != null) {
            for (i in 0 until cleanupArray.length()) {
                val fileName = cleanupArray.optString(i, "").trim()
                if (!CatalogRules.isValidLocalFileName(fileName)) {
                    rejected += CatalogRejection(id, "Unsafe legacyCleanupFiles entry '$fileName'")
                    return null
                }
                legacyCleanup += fileName
            }
        }

        val fileUri = obj.optString("fileUri", "").trim()
        val fileSha256 = obj.optStringOrNull("sha256")
        if (!CatalogRules.isValidSha256(fileSha256)) {
            rejected += CatalogRejection(id, "Invalid sha256 checksum")
            return null
        }

        val variants = parseVariants(obj.optJSONObject("variants"), id, rejected) ?: return null
        CatalogRules.modelSourcesError(backendType, variants.isNotEmpty(), markerFile, fileUri)?.let { reason ->
            rejected += CatalogRejection(id, reason)
            return null
        }

        val generationSize = CatalogRules.normalizedGenerationSize(obj.optInt("generationSize", 512))
        val approximateSize = CatalogRules.normalizedApproximateSize(obj.optString("approximateSize", "1GB"))
        val description = obj.optString("description", "").trim()
        val descriptionResKey = obj.optStringOrNull("descriptionResKey")
        val defaults = CatalogDefaultsMapper.parseDefaults(obj.optJSONObject("defaults"))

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
            fileSha256 = CatalogRules.normalizedSha256(fileSha256),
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
            if (!CatalogRules.isValidId(key)) {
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
                if (!CatalogRules.isValidRelativeRemotePath(remote, allowChipsetPlaceholder = false)) {
                    rejected += CatalogRejection(modelId, "Unsafe remote path '$remote' in variant '$key'")
                    return null
                }
                if (!CatalogRules.isValidLocalFileName(local)) {
                    rejected += CatalogRejection(modelId, "Unsafe local file '$local' in variant '$key'")
                    return null
                }
                if (!seenLocals.add(local)) {
                    rejected += CatalogRejection(modelId, "Duplicate local file '$local' in variant '$key'")
                    return null
                }
                if (!CatalogRules.isValidSharedKey(sharedKey)) {
                    rejected += CatalogRejection(modelId, "Invalid sharedKey '$sharedKey' in variant '$key'")
                    return null
                }
                if (!CatalogRules.isValidSha256(sha256)) {
                    rejected += CatalogRejection(modelId, "Invalid sha256 in variant '$key'")
                    return null
                }
                files += CatalogComponent(
                    remote = remote,
                    local = local,
                    sharedKey = sharedKey,
                    sha256 = CatalogRules.normalizedSha256(sha256),
                )
            }
            result[key] = CatalogVariant(
                key = key,
                label = CatalogRules.normalizedVariantLabel(vObj.optString("label", key), key),
                approximateSize = vObj.optStringOrNull("approximateSize"),
                files = files,
            )
        }
        return result
    }

    fun parseUpscalerEntry(
        obj: JSONObject,
        isFromRemote: Boolean,
        rejected: MutableList<CatalogRejection>,
    ): CatalogUpscalerEntry? {
        val id = obj.optString("id", "").trim()
        if (!CatalogRules.isValidId(id)) {
            rejected += CatalogRejection(id.ifBlank { "<missing-upscaler-id>" }, "Invalid upscaler id")
            return null
        }
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) {
            rejected += CatalogRejection(id, "Missing upscaler name")
            return null
        }
        val backendType = CatalogRules.normalizeWireValue(obj.optString("backendType", "upscaler"))
        if (backendType != "upscaler") {
            rejected += CatalogRejection(id, "Unsupported upscaler backendType '$backendType'")
            return null
        }
        val fileUri = obj.optString("fileUri", "").trim()
        if (!CatalogRules.isValidRelativeRemotePath(fileUri, allowChipsetPlaceholder = true)) {
            rejected += CatalogRejection(id, "Invalid upscaler fileUri '$fileUri'")
            return null
        }
        val fileName = obj.optString("fileName", "upscaler.bin").trim()
        if (fileName !in CatalogRules.VALID_UPSCALER_FILES) {
            rejected += CatalogRejection(id, "Unsupported upscaler fileName '$fileName'")
            return null
        }
        val sha256 = obj.optStringOrNull("sha256")
        if (!CatalogRules.isValidSha256(sha256)) {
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
            sha256 = CatalogRules.normalizedSha256(sha256),
            isFromRemote = isFromRemote,
        )
    }
}
