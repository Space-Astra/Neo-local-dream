package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.ImportResult
import java.io.File

/** Outcome of importing an embedding or LoRA asset, before resource strings are applied. */
internal sealed interface AssetCatalogImportOutcome {
    data class Imported(val fileNameWithoutExtension: String) : AssetCatalogImportOutcome
    data class Failed(val detail: String) : AssetCatalogImportOutcome
}

/** Maps a repository import [result] to feedback data, falling back when the error carries no message. */
internal fun assetCatalogImportOutcome(
    result: Result<File>,
    unknownError: String,
): AssetCatalogImportOutcome = result.fold(
    onSuccess = { AssetCatalogImportOutcome.Imported(it.nameWithoutExtension) },
    onFailure = { AssetCatalogImportOutcome.Failed(it.message ?: unknownError) },
)

/** Display name and raw clipboard payload for a preset imported from the clipboard. */
internal data class AssetCatalogPresetImportRequest(
    val name: String,
    val rawClipboard: String,
)

/**
 * Builds the clipboard import request, or null when the clipboard holds no usable payload.
 * Non-blank payloads keep their original whitespace for the repository parser.
 */
internal fun prepareAssetCatalogPresetImport(
    existingPresetCount: Int,
    rawClipboard: String?,
): AssetCatalogPresetImportRequest? {
    val payload = rawClipboard?.takeIf { it.isNotBlank() } ?: return null
    return AssetCatalogPresetImportRequest(
        name = presetImportName(existingPresetCount),
        rawClipboard = payload,
    )
}

/** Line count for a successful tag CSV import, or null when the import reported an error. */
internal fun assetCatalogTagImportLineCount(result: ImportResult): Int? = (result as? ImportResult.Success)?.lineCount
