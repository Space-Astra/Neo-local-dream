package io.github.xororz.localdream.utils.image

import org.json.JSONObject

internal fun buildImageReportPayload(
    modelName: String,
    prompt: String,
    negativePrompt: String,
    steps: Int,
    cfg: Float,
    seed: Long?,
    width: Int,
    height: Int,
    runOnCpu: Boolean,
    generationTime: String?,
    imageData: String,
): String = JSONObject().apply {
    put("model_name", modelName)
    put(
        "generation_params",
        JSONObject().apply {
            put("prompt", prompt)
            put("negative_prompt", negativePrompt)
            put("steps", steps)
            put("cfg", cfg)
            put("seed", seed ?: JSONObject.NULL)
            put("size", "${width}x$height")
            put("run_on_cpu", runOnCpu)
            put("generation_time", generationTime ?: JSONObject.NULL)
        },
    )
    put("image_data", imageData)
}.toString()
