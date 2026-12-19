package io.github.xororz.localdream.data.storage.shared

import io.github.xororz.localdream.data.storage.LinkMode
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.data.storage.SharedStoreStats
import java.util.Locale

internal sealed interface SharedRefRelease {
    data object Unchanged : SharedRefRelease
    data class Retained(val record: SharedBlobRecord) : SharedRefRelease
    data object Reclaimed : SharedRefRelease
}

internal data class SharedBlobUsage(
    val record: SharedBlobRecord,
    val sizeBytes: Long,
)

/**
 * Pure reference-count, rename and storage-savings reductions for the shared pool index.
 */
internal object SharedComponentRefRules {
    fun resolveIngestedSha256(incoming: String?, existing: String?): String? = incoming?.lowercase(Locale.ROOT) ?: existing

    fun withMaterializedRef(
        record: SharedBlobRecord,
        sizeBytes: Long,
        modelId: String,
        mode: LinkMode,
    ): SharedBlobRecord = record.copy(
        sizeBytes = sizeBytes,
        refModelIds = record.refModelIds + modelId,
        linkModes = record.linkModes + (modelId to mode),
    )

    fun withNewBlobRef(
        previous: SharedBlobRecord?,
        sharedKey: String,
        fileName: String,
        sizeBytes: Long,
        sourceRemote: String,
        sha256: String?,
        modelId: String,
        mode: LinkMode,
    ): SharedBlobRecord = SharedBlobRecord(
        sharedKey = sharedKey,
        fileName = fileName,
        sizeBytes = sizeBytes,
        sourceRemote = sourceRemote,
        sha256 = sha256,
        refModelIds = (previous?.refModelIds.orEmpty()) + modelId,
        linkModes = (previous?.linkModes.orEmpty()) + (modelId to mode),
    )

    fun releaseRef(record: SharedBlobRecord, modelId: String): SharedRefRelease {
        if (modelId !in record.refModelIds) return SharedRefRelease.Unchanged
        val remainingRefs = record.refModelIds - modelId
        val remainingModes = record.linkModes - modelId
        return if (remainingRefs.isEmpty()) {
            SharedRefRelease.Reclaimed
        } else {
            SharedRefRelease.Retained(
                record.copy(
                    refModelIds = remainingRefs,
                    linkModes = remainingModes,
                ),
            )
        }
    }

    fun renameRef(record: SharedBlobRecord, oldModelId: String, newModelId: String): SharedBlobRecord? {
        if (oldModelId !in record.refModelIds) return null
        val nextRefs = (record.refModelIds - oldModelId) + newModelId
        val oldMode = record.linkModes[oldModelId]
        val nextModes = (record.linkModes - oldModelId).let { map ->
            if (oldMode != null) map + (newModelId to oldMode) else map
        }
        return record.copy(refModelIds = nextRefs, linkModes = nextModes)
    }

    fun linkedRefCount(record: SharedBlobRecord): Int = record.refModelIds.count { id ->
        val mode = record.linkModes[id]
        mode == LinkMode.HARD_LINK || mode == LinkMode.SYMLINK
    }

    fun savedBytesFor(record: SharedBlobRecord, sizeBytes: Long): Long {
        val linkedRefs = linkedRefCount(record)
        return if (linkedRefs > 1) (linkedRefs - 1).toLong() * sizeBytes else 0L
    }

    fun aggregateStorageStats(usages: List<SharedBlobUsage>): SharedStoreStats {
        var blobCount = 0
        var physicalBytes = 0L
        var estimatedSavedBytes = 0L
        for (usage in usages) {
            blobCount++
            physicalBytes += usage.sizeBytes
            estimatedSavedBytes += savedBytesFor(usage.record, usage.sizeBytes)
        }
        return SharedStoreStats(
            blobCount = blobCount,
            physicalBytes = physicalBytes,
            estimatedSavedBytes = estimatedSavedBytes,
        )
    }
}
