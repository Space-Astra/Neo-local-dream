package io.github.xororz.localdream.data.storage

import android.annotation.SuppressLint
import android.content.Context
import android.system.Os
import android.util.Log
import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.catalog.ModelCatalogParser
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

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
 */
class SharedComponentStoreEngine(
    private val rootDirProvider: () -> File,
    private val linkStrategy: LinkStrategy,
) {
    private val lock = Any()

    private fun rootDir(): File = rootDirProvider()

    private fun indexFile(): File = File(rootDir(), INDEX_FILE_NAME)

    fun blobFileFor(sharedKey: String, fileName: String): File {
        require(ModelCatalogParser.isValidSharedKey(sharedKey)) { "Invalid sharedKey: $sharedKey" }
        require(ModelCatalogParser.isValidLocalFileName(fileName)) { "Invalid fileName: $fileName" }
        return File(File(rootDir(), sharedKey), fileName)
    }

    fun listAvailableBlobs(): List<SharedBlobRecord> = synchronized(lock) {
        loadIndexLocked().values
            .filter { record ->
                val file = runCatching { blobFileFor(record.sharedKey, record.fileName) }.getOrNull()
                file != null && file.isFile && file.length() > 0L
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
        val file = runCatching { blobFileFor(record.sharedKey, record.fileName) }.getOrNull()
            ?: return@synchronized null
        if (!file.isFile || file.length() <= 0L) return@synchronized null
        if (expectedSize > 0L && file.length() != expectedSize) return@synchronized null
        if (!expectedSha256.isNullOrBlank()) {
            val actualSha = record.sha256?.takeIf { it.equals(expectedSha256, ignoreCase = true) }
                ?: computeSha256(file)
            if (!actualSha.equals(expectedSha256, ignoreCase = true)) return@synchronized null
        }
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
        val mode = materializeFile(blobFile, targetFile, allowLink)

        val index = loadIndexLocked()
        val updated = record.copy(
            sizeBytes = blobFile.length(),
            refModelIds = record.refModelIds + modelId,
            linkModes = record.linkModes + (modelId to mode),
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
        if (!downloadedFile.renameTo(blobFile)) {
            downloadedFile.copyTo(blobFile, overwrite = true)
            downloadedFile.delete()
        }

        val mode = materializeFile(blobFile, targetFile, allowLink)
        val index = loadIndexLocked()
        val existing = index[sharedKey]
        val updated = SharedBlobRecord(
            sharedKey = sharedKey,
            fileName = fileName,
            sizeBytes = blobFile.length(),
            sourceRemote = sourceRemote,
            sha256 = sha256?.lowercase(Locale.ROOT) ?: existing?.sha256,
            refModelIds = (existing?.refModelIds.orEmpty()) + modelId,
            linkModes = (existing?.linkModes.orEmpty()) + (modelId to mode),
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
        if (!existingModelFile.isFile || existingModelFile.length() <= 0L) return@synchronized null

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
        val updated = SharedBlobRecord(
            sharedKey = sharedKey,
            fileName = fileName,
            sizeBytes = blobFile.length(),
            sourceRemote = sourceRemote,
            sha256 = prev?.sha256,
            refModelIds = (prev?.refModelIds.orEmpty()) + existingModelId,
            linkModes = (prev?.linkModes.orEmpty()) + (existingModelId to existingMode),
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
            if (modelId !in record.refModelIds) continue
            dirty = true
            val remainingRefs = record.refModelIds - modelId
            val remainingModes = record.linkModes - modelId
            if (remainingRefs.isEmpty()) {
                val keyDir = File(rootDir(), key)
                if (keyDir.exists()) {
                    keyDir.deleteRecursively()
                }
                iterator.remove()
                reclaimed++
            } else {
                index[key] = record.copy(
                    refModelIds = remainingRefs,
                    linkModes = remainingModes,
                )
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
            if (oldModelId !in record.refModelIds) continue
            dirty = true
            val nextRefs = (record.refModelIds - oldModelId) + newModelId
            val oldMode = record.linkModes[oldModelId]
            val nextModes = (record.linkModes - oldModelId).let { map ->
                if (oldMode != null) map + (newModelId to oldMode) else map
            }
            index[key] = record.copy(refModelIds = nextRefs, linkModes = nextModes)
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

        var blobCount = 0
        var physicalBytes = 0L
        var savedBytes = 0L

        for (record in index.values) {
            val file = runCatching { blobFileFor(record.sharedKey, record.fileName) }.getOrNull()
            if (file == null || !file.isFile) continue
            val size = file.length()
            blobCount++
            physicalBytes += size

            val linkedRefs = record.refModelIds.count { id ->
                val mode = record.linkModes[id]
                mode == LinkMode.HARD_LINK || mode == LinkMode.SYMLINK
            }
            if (linkedRefs > 1) {
                savedBytes += (linkedRefs - 1).toLong() * size
            }
        }
        SharedStoreStats(
            blobCount = blobCount,
            physicalBytes = physicalBytes,
            estimatedSavedBytes = savedBytes,
        )
    }

    private fun materializeFile(blobFile: File, targetFile: File, allowLink: Boolean): LinkMode {
        targetFile.parentFile?.mkdirs()
        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (allowLink) {
            val linked = linkStrategy.tryLink(blobFile, targetFile)
            if (linked != null && targetFile.exists()) {
                return linked
            }
        }
        val tmp = File(targetFile.parentFile, "${targetFile.name}.copytmp")
        try {
            blobFile.copyTo(tmp, overwrite = true)
            if (!tmp.renameTo(targetFile)) {
                tmp.copyTo(targetFile, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            tmp.delete()
            throw IOException("Failed to materialize shared component ${blobFile.name}", e)
        }
        return LinkMode.COPY
    }

    private fun loadIndexLocked(): MutableMap<String, SharedBlobRecord> {
        val file = indexFile()
        if (!file.isFile || file.length() <= 0L) return linkedMapOf()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val map = linkedMapOf<String, SharedBlobRecord>()
            val arr = root.optJSONArray("blobs") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString("sharedKey", "").trim()
                val fileName = obj.optString("fileName", "").trim()
                if (!ModelCatalogParser.isValidSharedKey(key) || !ModelCatalogParser.isValidLocalFileName(fileName)) {
                    continue
                }
                val refs = mutableSetOf<String>()
                val refsArr = obj.optJSONArray("refModelIds") ?: JSONArray()
                for (r in 0 until refsArr.length()) {
                    val id = refsArr.optString(r, "").trim()
                    if (id.isNotEmpty()) refs += id
                }
                val modes = mutableMapOf<String, LinkMode>()
                val modesObj = obj.optJSONObject("linkModes")
                if (modesObj != null) {
                    val keys = modesObj.keys()
                    while (keys.hasNext()) {
                        val mId = keys.next()
                        val rawMode = modesObj.optString(mId, "")
                        LinkMode.entries.firstOrNull { it.name == rawMode }?.let { modes[mId] = it }
                    }
                }
                val sha = obj.optString("sha256", "").trim().takeIf { it.isNotEmpty() }
                map[key] = SharedBlobRecord(
                    sharedKey = key,
                    fileName = fileName,
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    sourceRemote = obj.optString("sourceRemote", ""),
                    sha256 = sha,
                    refModelIds = refs,
                    linkModes = modes,
                )
            }
            map
        }.getOrElse { linkedMapOf() }
    }

    private fun saveIndexLocked(index: Map<String, SharedBlobRecord>) {
        val dir = rootDir().apply { mkdirs() }
        val arr = JSONArray()
        for (record in index.values) {
            val obj = JSONObject()
            obj.put("sharedKey", record.sharedKey)
            obj.put("fileName", record.fileName)
            obj.put("sizeBytes", record.sizeBytes)
            obj.put("sourceRemote", record.sourceRemote)
            if (!record.sha256.isNullOrBlank()) {
                obj.put("sha256", record.sha256)
            }
            val refsArr = JSONArray()
            record.refModelIds.sorted().forEach { refsArr.put(it) }
            obj.put("refModelIds", refsArr)

            val modesObj = JSONObject()
            record.linkModes.forEach { (id, mode) -> modesObj.put(id, mode.name) }
            obj.put("linkModes", modesObj)
            arr.put(obj)
        }
        val root = JSONObject()
        root.put("version", INDEX_VERSION)
        root.put("blobs", arr)

        val tmp = File(dir, "$INDEX_FILE_NAME.tmp")
        val target = File(dir, INDEX_FILE_NAME)
        tmp.writeText(root.toString(2), Charsets.UTF_8)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    companion object {
        const val INDEX_FILE_NAME = "shared_index.json"
        private const val INDEX_VERSION = 1

        fun computeSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered(64 * 1024).use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read < 0) break
                    digest.update(buf, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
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
