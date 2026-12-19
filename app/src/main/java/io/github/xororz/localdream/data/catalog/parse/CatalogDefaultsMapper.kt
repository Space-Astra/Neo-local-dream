package io.github.xororz.localdream.data.catalog.parse

import io.github.xororz.localdream.data.ModelConfig
import org.json.JSONObject

internal object CatalogDefaultsMapper {
    fun parseDefaults(obj: JSONObject?): ModelConfig {
        if (obj == null) return ModelConfig()
        val prompt = obj.optStringOrNullRaw("prompt")
        val negativePrompt = obj.optStringOrNullRaw("negativePrompt")
        val steps = CatalogRules.sanitizeSteps(obj.optFloatOrNull("steps"))
        val cfg = CatalogRules.sanitizeCfg(obj.optFloatOrNull("cfg"))
        val scheduler = CatalogRules.sanitizeScheduler(obj.optStringOrNull("scheduler"))
        val denoiseStrength = CatalogRules.sanitizeDenoiseStrength(obj.optFloatOrNull("denoiseStrength"))
        return ModelConfig(
            prompt = prompt,
            negativePrompt = negativePrompt,
            steps = steps,
            cfg = cfg,
            scheduler = scheduler,
            denoiseStrength = denoiseStrength,
        )
    }
}
