package io.github.xororz.localdream.data.catalog.parse

import io.github.xororz.localdream.data.catalog.CatalogDocument
import io.github.xororz.localdream.data.catalog.CatalogRejection
import org.json.JSONArray
import org.json.JSONObject

internal object CatalogDocumentParser {
    fun parse(rawJson: String, isFromRemote: Boolean): CatalogDocument {
        require(rawJson.toByteArray(Charsets.UTF_8).size <= CatalogRules.MAX_REMOTE_PAYLOAD_BYTES) {
            "Catalog payload exceeds maximum allowed size"
        }
        val root = JSONObject(rawJson)
        val schemaVersion = root.optInt("schemaVersion", -1)
        require(schemaVersion == CatalogRules.SUPPORTED_SCHEMA_VERSION) {
            "Unsupported catalog schemaVersion: $schemaVersion"
        }

        val catalogId = root.optString("catalogId", if (isFromRemote) "remote" else "builtin").trim()
        val updatedAt = root.optString("updatedAt", "").trim()

        val rejected = mutableListOf<CatalogRejection>()
        val models = parseEntries(
            array = root.optJSONArray("models") ?: JSONArray(),
            collectionName = "models",
            duplicateReason = "Duplicate model id in catalog",
            rejected = rejected,
            parseEntry = { obj -> CatalogEntryParser.parseModelEntry(obj, isFromRemote, rejected) },
            idOf = { it.id },
        )
        val upscalers = parseEntries(
            array = root.optJSONArray("upscalers") ?: JSONArray(),
            collectionName = "upscalers",
            duplicateReason = "Duplicate upscaler id in catalog",
            rejected = rejected,
            parseEntry = { obj -> CatalogEntryParser.parseUpscalerEntry(obj, isFromRemote, rejected) },
            idOf = { it.id },
        )

        return CatalogDocument(
            schemaVersion = schemaVersion,
            catalogId = catalogId,
            updatedAt = updatedAt,
            models = models,
            upscalers = upscalers,
            rejected = rejected,
        )
    }

    private fun <T> parseEntries(
        array: JSONArray,
        collectionName: String,
        duplicateReason: String,
        rejected: MutableList<CatalogRejection>,
        parseEntry: (JSONObject) -> T?,
        idOf: (T) -> String,
    ): List<T> {
        val entries = mutableListOf<T>()
        val seenIds = mutableSetOf<String>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
            if (obj == null) {
                rejected += CatalogRejection("$collectionName[$i]", "Entry is not a JSON object")
                continue
            }
            val parsed = parseEntry(obj)
            if (parsed != null) {
                val id = idOf(parsed)
                if (seenIds.add(id)) {
                    entries += parsed
                } else {
                    rejected += CatalogRejection(id, duplicateReason)
                }
            }
        }
        return entries
    }
}
