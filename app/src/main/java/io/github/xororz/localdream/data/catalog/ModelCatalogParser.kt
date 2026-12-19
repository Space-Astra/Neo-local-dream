package io.github.xororz.localdream.data.catalog

import io.github.xororz.localdream.data.catalog.parse.CatalogDocumentParser
import io.github.xororz.localdream.data.catalog.parse.CatalogRules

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
    const val SUPPORTED_SCHEMA_VERSION = CatalogRules.SUPPORTED_SCHEMA_VERSION
    const val MAX_REMOTE_PAYLOAD_BYTES = CatalogRules.MAX_REMOTE_PAYLOAD_BYTES

    val VALID_MODEL_BACKENDS = CatalogRules.VALID_MODEL_BACKENDS

    val DIT_BACKENDS = CatalogRules.DIT_BACKENDS

    val VALID_MARKERS = CatalogRules.VALID_MARKERS

    val VALID_UPSCALER_FILES = CatalogRules.VALID_UPSCALER_FILES

    fun parse(rawJson: String, isFromRemote: Boolean = false): Result<CatalogDocument> = runCatching {
        CatalogDocumentParser.parse(rawJson, isFromRemote)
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

    fun isSafeRemoteFeedUrl(url: String): Boolean = CatalogRules.isSafeRemoteFeedUrl(url)

    fun isValidId(id: String): Boolean = CatalogRules.isValidId(id)

    fun isValidLocalFileName(name: String): Boolean = CatalogRules.isValidLocalFileName(name)

    fun isValidRelativeRemotePath(path: String, allowChipsetPlaceholder: Boolean): Boolean = CatalogRules.isValidRelativeRemotePath(path, allowChipsetPlaceholder)

    fun isValidSharedKey(key: String?): Boolean = CatalogRules.isValidSharedKey(key)

    fun isValidSha256(hash: String?): Boolean = CatalogRules.isValidSha256(hash)

    fun expandChipsetPlaceholder(path: String, chipsetSuffix: String): String = CatalogRules.expandChipsetPlaceholder(path, chipsetSuffix)
}
