package io.github.xororz.localdream.data.storage

import android.annotation.SuppressLint
import android.content.Context
import android.system.Os
import android.util.Log
import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.storage.shared.SharedBlobStoreCore
import io.github.xororz.localdream.data.storage.shared.SharedComponentHash
import io.github.xororz.localdream.data.storage.shared.SharedComponentIndexCodec
import java.io.File

enum class LinkMode {
    HARD_LINK,
    SYMLINK,
    COPY,
}

fun interface LinkStrategy {
    /**
     * Attempts to materialize [blobFile] at [targetFile] without duplicating bytes.
     * Return [LinkMode.HARD_LINK] or [LinkMode.SYMLINK] on success, or null to fall
     * back to a standard file copy.
     */
    fun tryLink(blobFile: File, targetFile: File): LinkMode?
}

@Immutable
data class SharedBlobRecord(
    val sharedKey: String,
    val fileName: String,
    val sizeBytes: Long,
    val sourceRemote: String,
    val sha256: String? = null,
    val refModelIds: Set<String> = emptySet(),
    val linkModes: Map<String, LinkMode> = emptyMap(),
)

@Immutable
data class SharedStoreStats(
    val blobCount: Int = 0,
    val physicalBytes: Long = 0L,
    val estimatedSavedBytes: Long = 0L,
)

data class MaterializeResult(
    val record: SharedBlobRecord,
    val linkMode: LinkMode,
)

/**
 * Pure filesystem + JSON ref-counted engine backing [SharedComponentStore].
 * Separated from Android [Context] so every ref-count, hardlink/symlink/copy
 * fallback, and orphan-GC transition is deterministically unit-testable on JVM.
 * Delegates the implementation to the shared helper package.
 */
class SharedComponentStoreEngine(
    rootDirProvider: () -> File,
    linkStrategy: LinkStrategy,
) {
    private val core = SharedBlobStoreCore(rootDirProvider, linkStrategy)

    fun blobFileFor(sharedKey: String, fileName: String): File = core.blobFileFor(sharedKey, fileName)

    fun listAvailableBlobs(): List<SharedBlobRecord> = core.listAvailableBlobs()

    fun resolveReusableBlob(
        sharedKey: String,
        expectedSize: Long = -1L,
        expectedSha256: String? = null,
    ): SharedBlobRecord? = core.resolveReusableBlob(sharedKey, expectedSize, expectedSha256)

    fun materializeIntoModel(
        sharedKey: String,
        modelId: String,
        targetFile: File,
        allowLink: Boolean,
        expectedSize: Long = -1L,
        expectedSha256: String? = null,
    ): MaterializeResult? = core.materializeIntoModel(
        sharedKey = sharedKey,
        modelId = modelId,
        targetFile = targetFile,
        allowLink = allowLink,
        expectedSize = expectedSize,
        expectedSha256 = expectedSha256,
    )

    fun ingestFromDownloadedFile(
        sharedKey: String,
        fileName: String,
        sourceRemote: String,
        sha256: String?,
        downloadedFile: File,
        modelId: String,
        targetFile: File,
        allowLink: Boolean,
    ): MaterializeResult = core.ingestFromDownloadedFile(
        sharedKey = sharedKey,
        fileName = fileName,
        sourceRemote = sourceRemote,
        sha256 = sha256,
        downloadedFile = downloadedFile,
        modelId = modelId,
        targetFile = targetFile,
        allowLink = allowLink,
    )

    fun adoptExistingModelFile(
        sharedKey: String,
        fileName: String,
        sourceRemote: String,
        existingModelFile: File,
        existingModelId: String,
        allowLink: Boolean,
    ): SharedBlobRecord? = core.adoptExistingModelFile(
        sharedKey = sharedKey,
        fileName = fileName,
        sourceRemote = sourceRemote,
        existingModelFile = existingModelFile,
        existingModelId = existingModelId,
        allowLink = allowLink,
    )

    fun releaseModelRefs(modelId: String): Int = core.releaseModelRefs(modelId)

    fun renameModelRef(oldModelId: String, newModelId: String) = core.renameModelRef(oldModelId, newModelId)

    fun storageStats(): SharedStoreStats = core.storageStats()

    companion object {
        const val INDEX_FILE_NAME = SharedComponentIndexCodec.FILE_NAME

        fun computeSha256(file: File): String = SharedComponentHash.sha256(file)
    }
}

/**
 * Android-bound singleton managing `<ModelStorage.root>/shared_blobs/` for
 * zero-copy DiT weight deduplication (Qwen3-VL LLM, Vision mmproj, VAE, Tokenizer).
 */
class SharedComponentStore private constructor(private val context: Context) {
    private val engine = SharedComponentStoreEngine(
        rootDirProvider = { ModelStorage.sharedBlobsDir(context) },
        linkStrategy = AndroidOsLinkStrategy,
    )

    private fun allowNativeLinks(): Boolean = ModelStorage.location(context) == ModelStorage.Location.INTERNAL

    fun listAvailableBlobs(): List<SharedBlobRecord> = engine.listAvailableBlobs()

    fun resolveReusableBlob(
        sharedKey: String,
        expectedSize: Long = -1L,
        expectedSha256: String? = null,
    ): SharedBlobRecord? = engine.resolveReusableBlob(sharedKey, expectedSize, expectedSha256)

    fun materializeIntoModel(
        sharedKey: String,
        modelId: String,
        targetFile: File,
        expectedSize: Long = -1L,
        expectedSha256: String? = null,
    ): MaterializeResult? = engine.materializeIntoModel(
        sharedKey = sharedKey,
        modelId = modelId,
        targetFile = targetFile,
        allowLink = allowNativeLinks(),
        expectedSize = expectedSize,
        expectedSha256 = expectedSha256,
    )

    fun ingestFromDownloadedFile(
        sharedKey: String,
        fileName: String,
        sourceRemote: String,
        sha256: String?,
        downloadedFile: File,
        modelId: String,
        targetFile: File,
    ): MaterializeResult = engine.ingestFromDownloadedFile(
        sharedKey = sharedKey,
        fileName = fileName,
        sourceRemote = sourceRemote,
        sha256 = sha256,
        downloadedFile = downloadedFile,
        modelId = modelId,
        targetFile = targetFile,
        allowLink = allowNativeLinks(),
    )

    fun adoptExistingModelFile(
        sharedKey: String,
        fileName: String,
        sourceRemote: String,
        existingModelFile: File,
        existingModelId: String,
    ): SharedBlobRecord? = engine.adoptExistingModelFile(
        sharedKey = sharedKey,
        fileName = fileName,
        sourceRemote = sourceRemote,
        existingModelFile = existingModelFile,
        existingModelId = existingModelId,
        allowLink = allowNativeLinks(),
    )

    fun releaseModelRefs(modelId: String): Int = engine.releaseModelRefs(modelId)

    fun renameModelRef(oldModelId: String, newModelId: String) = engine.renameModelRef(oldModelId, newModelId)

    fun storageStats(): SharedStoreStats = engine.storageStats()

    private object AndroidOsLinkStrategy : LinkStrategy {
        override fun tryLink(blobFile: File, targetFile: File): LinkMode? {
            try {
                Os.link(blobFile.absolutePath, targetFile.absolutePath)
                return LinkMode.HARD_LINK
            } catch (e: Exception) {
                Log.d(TAG, "Os.link failed for ${blobFile.name}, trying symlink: ${e.message}")
            }
            try {
                Os.symlink(blobFile.absolutePath, targetFile.absolutePath)
                return LinkMode.SYMLINK
            } catch (e: Exception) {
                Log.d(TAG, "Os.symlink failed for ${blobFile.name}, falling back to copy: ${e.message}")
            }
            return null
        }
    }

    companion object {
        private const val TAG = "SharedComponentStore"

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: SharedComponentStore? = null

        fun getInstance(context: Context): SharedComponentStore = instance ?: synchronized(this) {
            instance ?: SharedComponentStore(context.applicationContext).also { instance = it }
        }
    }
}
