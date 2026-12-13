package io.github.xororz.localdream.data

import android.content.Context
import io.github.xororz.localdream.data.db.AppDatabase
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ParamShare
import io.github.xororz.localdream.utils.ParamShareField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class PresetRepository(context: Context) {
    private val dao = AppDatabase.get(context).generationPresetDao()

    fun observePresets(): Flow<List<GenerationPresetEntity>> = dao.observeAll()

    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun getAllOnce(): List<GenerationPresetEntity> = withContext(Dispatchers.IO) {
        dao.getAllOnce()
    }

    suspend fun savePreset(preset: GenerationPresetEntity): Long = withContext(Dispatchers.IO) {
        dao.upsert(preset.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleFavorite(id: Long, favorite: Boolean) = withContext(Dispatchers.IO) {
        dao.setFavorite(id, favorite, System.currentTimeMillis())
    }

    suspend fun deletePreset(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    suspend fun importFromSharePayload(name: String, rawClipboard: String): GenerationPresetEntity? = withContext(Dispatchers.IO) {
        val parsed = ParamShare.tryDecode(rawClipboard) ?: return@withContext null
        val entity = GenerationPresetEntity(
            name = name.trim(),
            prompt = parsed.prompt.orEmpty(),
            negativePrompt = parsed.negativePrompt.orEmpty(),
            steps = parsed.steps,
            cfg = parsed.cfg,
            seed = parsed.seed,
            scheduler = parsed.scheduler,
            denoiseStrength = parsed.denoiseStrength,
            updatedAt = System.currentTimeMillis(),
        )
        val newId = dao.upsert(entity)
        entity.copy(id = newId)
    }

    fun exportToSharePayload(preset: GenerationPresetEntity, useBase64: Boolean): String {
        val fields = mutableSetOf<ParamShareField>()
        if (preset.prompt.isNotBlank()) fields += ParamShareField.PROMPT
        if (preset.negativePrompt.isNotBlank()) fields += ParamShareField.NEGATIVE_PROMPT
        if (preset.steps != null) fields += ParamShareField.STEPS
        if (preset.cfg != null) fields += ParamShareField.CFG
        if (preset.seed != null) fields += ParamShareField.SEED
        if (!preset.scheduler.isNullOrBlank()) fields += ParamShareField.SCHEDULER
        if (preset.denoiseStrength != null) fields += ParamShareField.DENOISE_STRENGTH

        val params = GenerationParameters(
            steps = preset.steps ?: GenerationDefaults.GLOBAL.steps.toInt(),
            cfg = preset.cfg ?: GenerationDefaults.GLOBAL.cfg,
            seed = preset.seed,
            prompt = preset.prompt,
            negativePrompt = preset.negativePrompt,
            generationTime = null,
            width = 512,
            height = 512,
            runOnCpu = false,
            scheduler = preset.scheduler ?: GenerationDefaults.GLOBAL.scheduler,
            denoiseStrength = preset.denoiseStrength ?: GenerationDefaults.GLOBAL.denoiseStrength,
        )
        val json = ParamShare.buildJson(params = params, modelId = null, fields = fields)
        return ParamShare.encodeForClipboard(json, useBase64 = useBase64)
    }
}
