package io.github.xororz.localdream.data.storage.shared

import io.github.xororz.localdream.data.catalog.ModelCatalogParser
import io.github.xororz.localdream.data.storage.LinkMode
import io.github.xororz.localdream.data.storage.LinkStrategy
import io.github.xororz.localdream.data.storage.MaterializeResult
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.data.storage.SharedStoreStats
import java.io.File

/**
 * Implementation of the filesystem + JSON ref-counted shared blob store.
 * All index and file transitions are serialized on [lock]; the public
 * `SharedComponentStoreEngine` in `data.storage` delegates to this class.
 */
internal class SharedBlobStoreCore(
    private val rootDirProvider: () -> File,
    private val linkStrategy: LinkStrategy,
) {
    private val lock = Any()

    private fun rootDir(): File = rootDirProvider()

    private fun indexFile(): File = File(rootDir(), SharedComponentIndexCodec.FILE_NAME)

    fun blobFileFor(sharedKey: String, fileName: String): File = SharedComponentPaths.blobFile(rootDir(), sharedKey, fileName)

    fun listAvailableBlobs(): List<SharedBlobRecord> = synchronized(lock) {
        loadIndexLocked().values
            .filter { record ->
                val file = SharedComponentPaths.blobFileOrNull(rootDir(), record)
                file != null && SharedComponentFileOps.isNonEmptyFile(file)
            }
            .sortedBy { it.sharedKey }
    }

    fun resolveReusableBlob(
        sharedKey: String,
        expectedSize: Long = -1L,
        expectedSha256: String? = null,
    ): SharedBlobRecord? = synchronized(lock) {
        if (!ModelCatalogParser.isValidSharedKey(sharedKey)) return@synchronized null
        val index = loadIndexLocked()
        val record = index[sharedKey] ?: return@synchronized null
        val file = SharedComponentPaths.blobFileOrNull(rootDir(), record) ?: return@synchronized null
        if (!file.isFile || file.length() <= 0L) return@synchronized null
        val matches = SharedComponentHash.matchesExpected(
            actualSize = file.length(),
            cachedSha256 = record.sha256,
            expectedSize = expectedSize,
            expectedSha256 = expectedSha256,
            computeSha256 = { SharedComponentHash.sha256(file) },
        )
        if (!matches) return@synchronized null
        record
    }

    fun materializeIntoModel(
        sharedKey: String,
        modelId: String,
        targetFile: File,
        allowLink: Boolean,
        expectedSize: Long = -1L,
        expectedSha256: String? = null,
    ): MaterializeResult? = synchronized(lock) {
        val record = resolveReusableBlob(sharedKey, expectedSize, expectedSha256) ?: return@synchronized null
        val blobFile = blobFileFor(record.sharedKey, record.fileName)
        val mode = SharedComponentFileOps.materialize(blobFile, targetFile, allowLink, linkStrategy)

        val index = loadIndexLocked()
        val updated = SharedComponentRefRules.withMaterializedRef(
            record = record,
            sizeBytes = blobFile.length(),
            modelId = modelId,
            mode = mode,
        )
        index[sharedKey] = updated
        saveIndexLocked(index)
        MaterializeResult(record = updated, linkMode = mode)
    }

    /**
     * Moves or copies a freshly downloaded file into `shared_blobs/<sharedKey>/<fileName>`
     * and materializes it into [targetFile] under the model directory, incrementing the
     * ref count for [modelId].
     */
    fun ingestFromDownloadedFile(
        sharedKey: String,
        fileName: String,
        sourceRemote: String,
        sha256: String?,
        downloadedFile: File,
        modelId: String,
        targetFile: File,
        allowLink: Boolean,
    ): MaterializeResult = synchronized(lock) {
        require(ModelCatalogParser.isValidSharedKey(sharedKey)) { "Invalid sharedKey: $sharedKey" }
        require(ModelCatalogParser.isValidLocalFileName(fileName)) { "Invalid fileName: $fileName" }
        require(downloadedFile.isFile && downloadedFile.length() > 0L) {
            "Downloaded source file is missing or empty"
        }

        val blobFile = blobFileFor(sharedKey, fileName)
        blobFile.parentFile?.mkdirs()
        if (blobFile.exists()) blobFile.delete()
        SharedComponentFileOps.moveReplacing(downloadedFile, blobFile)

        val mode = SharedComponentFileOps.materialize(blobFile, targetFile, allowLink, linkStrategy)
        val index = loadIndexLocked()
        val existing = index[sharedKey]
        val updated = SharedComponentRefRules.withNewBlobRef(
            previous = existing,
            sharedKey = sharedKey,
            fileName = fileName,
            sizeBytes = blobFile.length(),
            sourceRemote = sourceRemote,
            sha256 = SharedComponentRefRules.resolveIngestedSha256(sha256, existing?.sha256),
            modelId = modelId,
            mode = mode,
        )
        index[sharedKey] = updated
        saveIndexLocked(index)
        MaterializeResult(record = updated, linkMode = mode)
    }

    /**
     * Adopts a component file that already exists inside an older installed model
     * directory (from before Phase 2) so a second model can share it without
     * re-downloading gigabytes over the network.
     */
    fun adoptExistingModelFile(
        sharedKey: String,
        fileName: String,
        sourceRemote: String,
        existingModelFile: File,
        existingModelId: String,
        allowLink: Boolean,
    ): SharedBlobRecord? = synchronized(lock) {
        if (!ModelCatalogParser.isValidSharedKey(sharedKey)) return@synchronized null
        if (!ModelCatalogParser.isValidLocalFileName(fileName)) return@synchronized null
        if (!SharedComponentFileOps.isNonEmptyFile(existingModelFile)) return@synchronized null

        val blobFile = blobFileFor(sharedKey, fileName)
        blobFile.parentFile?.mkdirs()
        val existingMode = if (!blobFile.exists()) {
            if (allowLink) {
                linkStrategy.tryLink(existingModelFile, blobFile) ?: run {
                    existingModelFile.copyTo(blobFile, overwrite = true)
                    LinkMode.COPY
                }
            } else {
                existingModelFile.copyTo(blobFile, overwrite = true)
                LinkMode.COPY
            }
        } else {
            LinkMode.COPY
        }

        val index = loadIndexLocked()
        val prev = index[sharedKey]
        val updated = SharedComponentRefRules.withNewBlobRef(
            previous = prev,
            sharedKey = sharedKey,
            fileName = fileName,
            sizeBytes = blobFile.length(),
            sourceRemote = sourceRemote,
            sha256 = prev?.sha256,
            modelId = existingModelId,
            mode = existingMode,
        )
        index[sharedKey] = updated
        saveIndexLocked(index)
        updated
    }

    fun releaseModelRefs(modelId: String): Int = synchronized(lock) {
        val index = loadIndexLocked()
        if (index.isEmpty()) return@synchronized 0

        var reclaimed = 0
        var dirty = false
        val iterator = index.entries.iterator()
        while (iterator.hasNext()) {
            val (key, record) = iterator.next()
            when (val release = SharedComponentRefRules.releaseRef(record, modelId)) {
                SharedRefRelease.Unchanged -> Unit

                SharedRefRelease.Reclaimed -> {
                    dirty = true
                    val keyDir = SharedComponentPaths.keyDir(rootDir(), key)
                    if (keyDir.exists()) {
                        keyDir.deleteRecursively()
                    }
                    iterator.remove()
                    reclaimed++
                }

                is SharedRefRelease.Retained -> {
                    dirty = true
                    index[key] = release.record
                }
            }
        }
        if (dirty) {
            saveIndexLocked(index)
        }
        reclaimed
    }

    fun renameModelRef(oldModelId: String, newModelId: String) = synchronized(lock) {
        if (oldModelId == newModelId) return@synchronized
        val index = loadIndexLocked()
        var dirty = false
        for ((key, record) in index.entries.toList()) {
            val renamed = SharedComponentRefRules.renameRef(record, oldModelId, newModelId) ?: continue
            dirty = true
            index[key] = renamed
        }
        if (dirty) {
            saveIndexLocked(index)
        }
    }

    /**
     * Computes actual shared blob footprint and bytes avoided via hardlinks/symlinks.
     * Note: for a hardlinked/symlinked blob referenced by N models, `models/` traversal
     * sees `N * sizeBytes`, while only 1 physical copy exists on disk — saving
     * `(linkedCount - 1).coerceAtLeast(0) * sizeBytes` across models, plus avoiding
     * double-counting the `shared_blobs/` anchor itself when at least one model hardlinks it.
     */
    fun storageStats(): SharedStoreStats = synchronized(lock) {
        val index = loadIndexLocked()
        if (index.isEmpty()) return@synchronized SharedStoreStats()

        val usages = index.values.mapNotNull { record ->
            val file = SharedComponentPaths.blobFileOrNull(rootDir(), record)
            if (file == null || !file.isFile) null else SharedBlobUsage(record, file.length())
        }
        SharedComponentRefRules.aggregateStorageStats(usages)
    }

    private fun loadIndexLocked(): MutableMap<String, SharedBlobRecord> = SharedComponentIndexCodec.readOrEmpty(indexFile())

    private fun saveIndexLocked(index: Map<String, SharedBlobRecord>) {
        SharedComponentIndexCodec.write(rootDir(), index, INDEX_VERSION)
    }

    companion object {
        private const val INDEX_VERSION = 1
    }
}
