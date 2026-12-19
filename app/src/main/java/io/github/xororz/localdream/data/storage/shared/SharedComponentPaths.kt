package io.github.xororz.localdream.data.storage.shared

import io.github.xororz.localdream.data.catalog.ModelCatalogParser
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import java.io.File

/**
 * Shared dedup-pool key / file-name validation and path layout rules:
 * `<root>/<sharedKey>/<fileName>`.
 */
internal object SharedComponentPaths {
    fun blobFile(rootDir: File, sharedKey: String, fileName: String): File {
        require(ModelCatalogParser.isValidSharedKey(sharedKey)) { "Invalid sharedKey: $sharedKey" }
        require(ModelCatalogParser.isValidLocalFileName(fileName)) { "Invalid fileName: $fileName" }
        return File(File(rootDir, sharedKey), fileName)
    }

    fun keyDir(rootDir: File, sharedKey: String): File = File(rootDir, sharedKey)

    fun blobFileOrNull(rootDir: File, record: SharedBlobRecord): File? = runCatching { blobFile(rootDir, record.sharedKey, record.fileName) }.getOrNull()
}
