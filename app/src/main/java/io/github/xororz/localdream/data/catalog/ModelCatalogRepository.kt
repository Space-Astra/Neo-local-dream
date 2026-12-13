package io.github.xororz.localdream.data.catalog

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.utils.Http
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Loads the built-in declarative model catalog from `assets/model_catalog.json`
 * and optionally overlays a strictly validated remote catalog cached under
 * `filesDir/catalog_cache/remote_catalog.json`.
 */
class ModelCatalogRepository private constructor(private val context: Context) {
    private val preferences = GenerationPreferences(context)
    private val mutex = Mutex()

    private val client = Http.client.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedDocument: CatalogDocument? = null

    private val _syncStatus = MutableStateFlow(CatalogSyncStatus())
    val syncStatus: StateFlow<CatalogSyncStatus> = _syncStatus.asStateFlow()

    fun loadMergedCatalogBlocking(): CatalogDocument {
        cachedDocument?.let { return it }
        synchronized(this) {
            cachedDocument?.let { return it }
            val builtIn = loadBuiltInCatalog()
            val remote = loadCachedRemoteCatalog()
            val merged = ModelCatalogParser.merge(builtIn, remote)
            cachedDocument = merged
            updateSyncStatusLocked(remote, lastError = null)
            return merged
        }
    }

    suspend fun getCatalog(): CatalogDocument = withContext(Dispatchers.IO) {
        val feedUrl = preferences.getRemoteCatalogUrl()
        val doc = loadMergedCatalogBlocking()
        _syncStatus.value = _syncStatus.value.copy(remoteFeedUrl = feedUrl)
        doc
    }

    suspend fun refreshRemoteCatalog(feedUrl: String): Result<CatalogDocument> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val trimmed = feedUrl.trim()
            if (trimmed.isEmpty()) {
                clearRemoteCatalogCache()
                preferences.saveRemoteCatalogUrl("")
                val builtIn = loadBuiltInCatalog()
                cachedDocument = builtIn
                _syncStatus.value = CatalogSyncStatus(
                    hasRemoteCache = false,
                    remoteFeedUrl = "",
                    remoteUpdatedAt = null,
                    remoteModelCount = 0,
                    rejectedCount = builtIn.rejected.size,
                    lastError = null,
                )
                return@withContext Result.success(builtIn)
            }

            if (!ModelCatalogParser.isSafeRemoteFeedUrl(trimmed)) {
                val err = IllegalArgumentException("Remote catalog URL must use https://")
                _syncStatus.value = _syncStatus.value.copy(lastError = err.message)
                return@withContext Result.failure(err)
            }

            runCatching {
                val request = Request.Builder()
                    .url(trimmed)
                    .header("Accept", "application/json")
                    .build()

                val bodyText = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IOException("Empty catalog response")
                    val bytes = body.bytes()
                    if (bytes.size > ModelCatalogParser.MAX_REMOTE_PAYLOAD_BYTES) {
                        throw IOException("Remote catalog exceeds 2MB limit")
                    }
                    String(bytes, Charsets.UTF_8)
                }

                val parsedRemote = ModelCatalogParser.parse(bodyText, isFromRemote = true).getOrThrow()
                require(parsedRemote.models.isNotEmpty() || parsedRemote.upscalers.isNotEmpty()) {
                    "Remote catalog contains no valid entries"
                }

                writeRemoteCacheAtomically(bodyText)
                preferences.saveRemoteCatalogUrl(trimmed)

                val builtIn = loadBuiltInCatalog()
                val merged = ModelCatalogParser.merge(builtIn, parsedRemote)
                cachedDocument = merged
                _syncStatus.value = CatalogSyncStatus(
                    hasRemoteCache = true,
                    remoteFeedUrl = trimmed,
                    remoteUpdatedAt = parsedRemote.updatedAt.ifBlank { null },
                    remoteModelCount = parsedRemote.models.size,
                    rejectedCount = parsedRemote.rejected.size,
                    lastError = null,
                )
                merged
            }.onFailure { err ->
                Log.w(TAG, "Remote catalog refresh failed: ${err.message}")
                _syncStatus.value = _syncStatus.value.copy(
                    remoteFeedUrl = trimmed,
                    lastError = err.message ?: "Refresh failed",
                )
            }
        }
    }

    suspend fun clearRemoteCatalog(): CatalogDocument = refreshRemoteCatalog("").getOrThrow()

    fun resolveStringResource(resKey: String?, fallback: String): String {
        val resId = resKey?.let { RESOURCE_MAP[it] }
        return if (resId != null) context.getString(resId) else fallback
    }

    private fun loadBuiltInCatalog(): CatalogDocument {
        val json = context.assets.open(ASSET_FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val doc = ModelCatalogParser.parse(json, isFromRemote = false).getOrElse { err ->
            Log.e(TAG, "Failed to parse built-in catalog asset", err)
            CatalogDocument(
                schemaVersion = ModelCatalogParser.SUPPORTED_SCHEMA_VERSION,
                catalogId = "empty-fallback",
                updatedAt = "",
                models = emptyList(),
                upscalers = emptyList(),
            )
        }
        if (doc.rejected.isNotEmpty()) {
            Log.w(TAG, "Built-in catalog had ${doc.rejected.size} rejected entries: ${doc.rejected}")
        }
        return doc
    }

    private fun loadCachedRemoteCatalog(): CatalogDocument? {
        val file = remoteCacheFile()
        if (!file.isFile || file.length() <= 0L) return null
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            ModelCatalogParser.parse(raw, isFromRemote = true).getOrThrow()
        }.onFailure { err ->
            Log.w(TAG, "Ignoring invalid cached remote catalog: ${err.message}")
        }.getOrNull()
    }

    private fun writeRemoteCacheAtomically(rawJson: String) {
        val dir = File(context.filesDir, CACHE_DIR_NAME).apply { mkdirs() }
        val tmp = File(dir, "$REMOTE_CACHE_FILE.tmp")
        val target = File(dir, REMOTE_CACHE_FILE)
        tmp.writeText(rawJson, Charsets.UTF_8)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun clearRemoteCatalogCache() {
        remoteCacheFile().delete()
    }

    private fun remoteCacheFile(): File = File(File(context.filesDir, CACHE_DIR_NAME), REMOTE_CACHE_FILE)

    private fun updateSyncStatusLocked(remote: CatalogDocument?, lastError: String?) {
        _syncStatus.value = _syncStatus.value.copy(
            hasRemoteCache = remote != null,
            remoteUpdatedAt = remote?.updatedAt?.ifBlank { null },
            remoteModelCount = remote?.models?.size ?: 0,
            rejectedCount = remote?.rejected?.size ?: 0,
            lastError = lastError,
        )
    }

    companion object {
        private const val TAG = "ModelCatalogRepository"
        const val ASSET_FILE_NAME = "model_catalog.json"
        const val CACHE_DIR_NAME = "catalog_cache"
        const val REMOTE_CACHE_FILE = "remote_catalog.json"

        // Explicit static lookup table avoids Resources.getIdentifier() reflection
        // so R8 resource shrinking stays 100% accurate and fast.
        private val RESOURCE_MAP: Map<String, Int> = mapOf(
            "z_image_turbo_description" to R.string.z_image_turbo_description,
            "flux2_klein_description" to R.string.flux2_klein_description,
            "flux2_klein_9b_description" to R.string.flux2_klein_9b_description,
            "flux3_description" to R.string.flux3_description,
            "qwen_image_2_1_description" to R.string.qwen_image_2_1_description,
            "qwen_image_2_1_turbo_description" to R.string.qwen_image_2_1_turbo_description,
            "krea_2_turbo_description" to R.string.krea_2_turbo_description,
            "flux2_klein_base_4b_description" to R.string.flux2_klein_base_4b_description,
            "flux2_klein_base_9b_description" to R.string.flux2_klein_base_9b_description,
            "anima_base_v1_description" to R.string.anima_base_v1_description,
            "anima_novaanime_v3_description" to R.string.anima_novaanime_v3_description,
            "anima_cyberrealistic_v3_description" to R.string.anima_cyberrealistic_v3_description,
            "illustrious_v17_dmd2_description" to R.string.illustrious_v17_dmd2_description,
            "animagine_v4_description" to R.string.animagine_v4_description,
            "cyberrealistic_description" to R.string.cyberrealistic_description,
            "dmd2_description" to R.string.dmd2_description,
            "illustriousv16_description" to R.string.illustriousv16_description,
            "anythingv5_description" to R.string.anythingv5_description,
            "qteamix_description" to R.string.qteamix_description,
            "cuteyukimix_description" to R.string.cuteyukimix_description,
            "absolutereality_description" to R.string.absolutereality_description,
            "chilloutmix_description" to R.string.chilloutmix_description,
            "upscaler_anime" to R.string.upscaler_anime,
            "upscaler_anime_desc" to R.string.upscaler_anime_desc,
            "upscaler_realistic" to R.string.upscaler_realistic,
            "upscaler_realistic_desc" to R.string.upscaler_realistic_desc,
        )

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: ModelCatalogRepository? = null

        fun getInstance(context: Context): ModelCatalogRepository = instance ?: synchronized(this) {
            instance ?: ModelCatalogRepository(context.applicationContext).also { instance = it }
        }
    }
}
