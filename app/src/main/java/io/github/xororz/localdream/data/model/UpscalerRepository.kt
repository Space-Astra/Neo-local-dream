package io.github.xororz.localdream.data.model

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.catalog.CatalogUpscalerEntry
import io.github.xororz.localdream.data.catalog.ModelCatalogParser
import io.github.xororz.localdream.data.catalog.ModelCatalogRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class UpscalerRepository private constructor(private val context: Context) {
    private val generationPreferences = GenerationPreferences(context)
    private val catalogRepository = ModelCatalogRepository.getInstance(context)
    private val refreshMutex = Mutex()

    var upscalers by mutableStateOf<List<UpscalerModel>>(emptyList())
        private set

    private var isLoaded = false

    suspend fun ensureLoaded() {
        if (isLoaded) return
        refreshMutex.withLock {
            if (isLoaded) return
            val baseUrl = generationPreferences.getBaseUrl()
            upscalers = withContext(Dispatchers.IO) { initializeUpscalers(baseUrl) }
            isLoaded = true
        }
    }

    private fun initializeUpscalers(baseUrl: String): List<UpscalerModel> {
        val soc = DeviceSoc.current()
        val suffix = SocRules.chipsetSuffix(soc) ?: "min"
        val catalog = catalogRepository.loadMergedCatalogBlocking()
        val catalogIds = catalog.upscalers.map { it.id }.toSet()
        dynamicCatalogUpscalerIds = catalogIds

        val builtIns = catalog.upscalers.map { entry ->
            toUpscalerModel(entry, baseUrl, suffix)
        }
        return builtIns + scanCustomUpscalers(catalogIds + BUILT_IN_UPSCALER_IDS)
    }

    private fun toUpscalerModel(
        entry: CatalogUpscalerEntry,
        baseUrl: String,
        suffix: String,
    ): UpscalerModel {
        val expandedUri = ModelCatalogParser.expandChipsetPlaceholder(entry.fileUri, suffix)
        val weightFile = Model.resolveUpscalerFile(context, entry.id)
        return UpscalerModel(
            id = entry.id,
            name = catalogRepository.resolveStringResource(entry.nameResKey, entry.name),
            description = catalogRepository.resolveStringResource(entry.descriptionResKey, entry.description),
            baseUrl = baseUrl,
            fileUri = expandedUri,
            isDownloaded = weightFile != null,
            fileName = weightFile?.name ?: entry.fileName,
            sha256 = entry.sha256,
            isFromRemoteCatalog = entry.isFromRemote,
        )
    }

    private fun scanCustomUpscalers(reservedUpscalerIds: Set<String>): List<UpscalerModel> {
        val modelsDir = Model.getModelsDir(context)
        if (!modelsDir.isDirectory) return emptyList()
        val result = mutableListOf<UpscalerModel>()
        modelsDir.listFiles()?.forEach { dir ->
            if (!dir.isDirectory) return@forEach
            val id = dir.name
            if (id in reservedUpscalerIds) return@forEach
            val weightFile = Model.resolveUpscalerFile(context, id) ?: return@forEach
            val displayName = UpscalerFiles.customDisplayName(id)
            val backendTag = UpscalerFiles.backendTag(weightFile.name)
            result += UpscalerModel(
                id = id,
                name = displayName,
                description = backendTag,
                baseUrl = "",
                fileUri = "",
                isDownloaded = true,
                isCustom = true,
                fileName = weightFile.name,
            )
        }
        return result.sortedBy { it.name.lowercase() }
    }

    // Re-read the base URL and rebuild the upscaler list so a base-URL change
    // in settings takes effect without an app restart. Mirrors
    // ModelRepository.refreshAllModels(); the singleton otherwise caches the
    // URL captured at first ensureLoaded().
    suspend fun refreshBaseUrl() {
        refreshAll()
    }

    suspend fun refreshAll() {
        refreshMutex.withLock {
            val baseUrl = generationPreferences.getBaseUrl()
            upscalers = withContext(Dispatchers.IO) { initializeUpscalers(baseUrl) }
            isLoaded = true
        }
    }

    suspend fun importCustomUpscaler(uri: Uri): Result<UpscalerModel> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "custom_upscaler.mnn"

            val targetFileName = UpscalerFiles.targetFileNameFor(rawName)

            val stem = UpscalerFiles.customStem(rawName, "upscaler_${System.currentTimeMillis()}")
            val modelsDir = Model.getModelsDir(context)
            val candidateId = UpscalerFiles.uniqueCustomId(modelsDir, stem)

            val targetDir = File(modelsDir, candidateId).apply { mkdirs() }
            val targetFile = File(targetDir, targetFileName)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    targetFile.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Cannot open selected upscaler file")
                if (targetFile.length() <= 0L) {
                    throw IllegalStateException("Selected upscaler file is empty")
                }
            } catch (e: Exception) {
                targetDir.deleteRecursively()
                throw e
            }

            refreshAll()
            upscalers.first { it.id == candidateId }
        }
    }

    suspend fun deleteUpscaler(upscalerId: String): Boolean = withContext(Dispatchers.IO) {
        val dir = File(Model.getModelsDir(context), upscalerId)
        val deleted = !dir.exists() || dir.deleteRecursively()
        if (deleted) {
            refreshAll()
        }
        deleted
    }

    suspend fun refreshUpscalerState(upscalerId: String) {
        refreshMutex.withLock {
            val current = upscalers
            upscalers = withContext(Dispatchers.IO) {
                current.map { upscaler ->
                    if (upscaler.id == upscalerId) {
                        val weightFile = Model.resolveUpscalerFile(context, upscaler.id)
                        upscaler.copy(
                            isDownloaded = weightFile != null,
                            fileName = weightFile?.name ?: upscaler.fileName,
                        )
                    } else {
                        upscaler
                    }
                }
            }
        }
    }

    companion object {
        val BUILT_IN_UPSCALER_IDS = setOf("upscaler_anime", "upscaler_realistic")

        @Volatile
        private var dynamicCatalogUpscalerIds: Set<String> = emptySet()

        fun allReservedUpscalerIds(): Set<String> = BUILT_IN_UPSCALER_IDS + dynamicCatalogUpscalerIds

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: UpscalerRepository? = null

        fun getInstance(context: Context): UpscalerRepository = instance ?: synchronized(this) {
            instance ?: UpscalerRepository(context.applicationContext).also { instance = it }
        }
    }
}
