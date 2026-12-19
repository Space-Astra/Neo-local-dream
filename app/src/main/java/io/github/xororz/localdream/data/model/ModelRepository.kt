package io.github.xororz.localdream.data.model

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DitEngine
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelConfig
import io.github.xororz.localdream.data.catalog.CatalogModelEntry
import io.github.xororz.localdream.data.catalog.ModelCatalogParser
import io.github.xororz.localdream.data.catalog.ModelCatalogRepository
import io.github.xororz.localdream.data.catalog.SocGate
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ModelRepository private constructor(private val context: Context) {
    private val generationPreferences = GenerationPreferences(context)
    private val catalogRepository = ModelCatalogRepository.getInstance(context)
    private val refreshMutex = Mutex()

    // Read by catalog model builders during a scan; refreshed from
    // preferences at the start of every refresh, always under refreshMutex.
    private var baseUrl = "https://huggingface.co/"
    private var variantOverrides: Map<String, String> = emptyMap()

    var models by mutableStateOf<List<Model>>(emptyList())
        private set

    // False until the first disk scan completes; lets the UI tell "still
    // loading" apart from "genuinely no models".
    var isLoaded by mutableStateOf(false)
        private set

    suspend fun ensureLoaded() {
        if (isLoaded) return
        refreshAllModels()
    }

    private fun scanCustomModels(): List<Model> {
        val modelsDir = Model.getModelsDir(context)
        val customModels = mutableListOf<Model>()

        if (modelsDir.exists() && modelsDir.isDirectory) {
            modelsDir.listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach

                val modelId = dir.name
                if (isReservedModelId(modelId)) {
                    Log.w(
                        "ModelRepository",
                        "skip custom model '$modelId': id conflicts with a built-in model",
                    )
                    return@forEach
                }

                val layout = ModelScanRules.classifyCustomModel(dir, DitEngine.isSupportedDevice())
                    ?: return@forEach
                customModels.add(
                    createCustomModel(
                        modelDir = dir,
                        isNpu = layout.isNpu,
                        isSdxl = layout.isSdxl,
                        isAnima = layout.isAnima,
                        ditKind = layout.ditKind,
                    ),
                )
            }
        }

        return customModels.sortedBy { it.name.lowercase() }
    }

    private fun createCustomModel(
        modelDir: File,
        isNpu: Boolean = false,
        isSdxl: Boolean = false,
        isAnima: Boolean = false,
        ditKind: String = "",
    ): Model {
        val modelId = modelDir.name
        // Imported models have no code-level defaults: config.json (if
        // bundled in the zip) wins, the generic placeholder prompts below
        // only fill what it leaves unset.
        val placeholders = ModelConfig(
            prompt = "masterpiece, best quality, a cat sat on a mat,",
            negativePrompt = "lowres, bad anatomy, bad hands, missing fingers, extra fingers, bad arms, missing legs, missing arms, poorly drawn face, bad face, fused face, cloned face, three crus, fused feet, fused thigh, extra crus, ugly fingers, horn, huge eyes, worst face, 2girl, long fingers, disconnected limbs,",
        )
        val config = ModelConfig.read(modelDir) ?: ModelConfig()

        return Model(
            id = modelId,
            name = modelId,
            description = context.getString(R.string.custom_model),
            baseUrl = "",
            generationSize = if (isSdxl || isAnima) 1024 else 512,
            approximateSize = "Custom",
            isDownloaded = true,
            configDefaults = config.withFallback(placeholders),
            runOnCpu = !isNpu,
            isCustom = true,
            isSdxl = isSdxl,
            isAnima = isAnima,
            ditKind = ditKind,
        )
    }

    private fun initializeModels(): List<Model> {
        val catalog = catalogRepository.loadMergedCatalogBlocking()
        ReservedModelIds.updateCatalogIds(catalog.models.map { it.id }.toSet())

        val customModels = scanCustomModels()
        val soc = DeviceSoc.current()
        val chipsetSuffix = SocRules.chipsetSuffix(soc) ?: "min"
        val preferConvRot = DitEngine.usesConvRotWeights()

        val predefinedModels = catalog.models
            .filter { passesSocGate(it.socGate, soc) }
            .map { entry ->
                toModel(
                    entry = entry,
                    chipsetSuffix = chipsetSuffix,
                    preferConvRot = preferConvRot,
                    variantOverrideKey = variantOverrides[entry.id],
                )
            }

        return customModels + predefinedModels.map { applyConfigDefaults(it) }
    }

    private fun passesSocGate(gate: SocGate, soc: String): Boolean = when (gate) {
        SocGate.NONE -> true
        SocGate.DIT_8550 -> DitEngine.isSupportedDevice()
        SocGate.SDXL_8650 -> SocRules.isSdxlCapableSoc(soc)
        SocGate.QUALCOMM_NPU -> Model.isQualcommDevice()
    }

    private fun toModel(
        entry: CatalogModelEntry,
        chipsetSuffix: String,
        preferConvRot: Boolean,
        variantOverrideKey: String?,
    ): Model {
        if (entry.legacyCleanupFiles.isNotEmpty()) {
            val modelDir = File(Model.getModelsDir(context), entry.id)
            if (modelDir.isDirectory) {
                entry.legacyCleanupFiles.forEach { fileName ->
                    if (ModelCatalogParser.isValidLocalFileName(fileName)) {
                        File(modelDir, fileName).delete()
                    }
                }
            }
        }

        val resolvedVariant = entry.resolveVariant(
            preferConvRot = preferConvRot,
            overrideKey = variantOverrideKey,
        )
        val packageComponents = resolvedVariant?.files.orEmpty()
        val packageFiles = packageComponents.map { it.toLegacyPackagePair() }
        val expandedFileUri = if (entry.fileUri.isNotEmpty()) {
            ModelCatalogParser.expandChipsetPlaceholder(entry.fileUri, chipsetSuffix)
        } else {
            ""
        }

        val isDownloaded = if (entry.isDit) {
            Model.isDitPackageDownloaded(
                context = context,
                modelId = entry.id,
                ditKind = entry.ditKind,
                packageFiles = packageFiles,
                availableVariants = entry.variants,
            )
        } else {
            Model.isModelDownloaded(context, entry.id, isCustom = false)
        }

        return Model(
            id = entry.id,
            name = entry.name,
            description = catalogRepository.resolveStringResource(
                entry.descriptionResKey,
                entry.description,
            ),
            baseUrl = baseUrl,
            fileUri = expandedFileUri,
            generationSize = entry.generationSize,
            approximateSize = resolvedVariant?.approximateSize ?: entry.approximateSize,
            isDownloaded = isDownloaded,
            codeDefaults = entry.defaults,
            runOnCpu = entry.runOnCpu,
            isCustom = false,
            isSdxl = entry.isSdxl,
            isAnima = entry.isAnima,
            ditKind = entry.ditKind,
            packageFiles = packageFiles,
            packageComponents = packageComponents,
            availableVariants = entry.variants,
            selectedVariantKey = resolvedVariant?.key ?: CatalogModelEntry.VARIANT_DEFAULT,
            fileSha256 = entry.fileSha256,
            isFromRemoteCatalog = entry.isFromRemote,
        )
    }

    // Load config.json shipped inside the model's downloaded files, keeping
    // any values already merged into configDefaults (e.g. the custom model
    // placeholders) as fallback.
    private fun applyConfigDefaults(model: Model): Model {
        val config = ModelConfig.read(File(Model.getModelsDir(context), model.id)) ?: return model
        return model.copy(configDefaults = config.withFallback(model.configDefaults))
    }

    suspend fun refreshModelState(modelId: String) {
        refreshMutex.withLock {
            val current = models
            models = withContext(Dispatchers.IO) {
                current.map { model ->
                    if (model.id == modelId) {
                        val isDownloaded = if (model.isDit) {
                            Model.isDitPackageDownloaded(
                                context,
                                modelId,
                                model.ditKind,
                                model.packageFiles,
                                model.availableVariants,
                            )
                        } else {
                            Model.isModelDownloaded(context, modelId, model.isCustom)
                        }
                        applyConfigDefaults(
                            model.copy(isDownloaded = isDownloaded),
                        )
                    } else {
                        model
                    }
                }
            }
        }
    }

    suspend fun refreshAllModels() {
        refreshMutex.withLock {
            baseUrl = generationPreferences.getBaseUrl()
            variantOverrides = generationPreferences.getAllModelVariantOverrides()
            models = withContext(Dispatchers.IO) { initializeModels() }
            isLoaded = true
        }
    }

    companion object {
        fun isReservedModelId(id: String, ignoreCase: Boolean = false): Boolean = ReservedModelIds.isReserved(id, ignoreCase)

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: ModelRepository? = null

        fun getInstance(context: Context): ModelRepository = instance ?: synchronized(this) {
            instance ?: ModelRepository(context.applicationContext).also { instance = it }
        }
    }
}
