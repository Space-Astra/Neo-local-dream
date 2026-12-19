package io.github.xororz.localdream.service.background

import org.json.JSONObject

internal sealed interface GenerationStreamEvent {
    data object Ignore : GenerationStreamEvent

    data object Done : GenerationStreamEvent

    data class Progress(
        val progress: Float,
        val step: Int,
        val totalSteps: Int,
        val image: String,
        val format: String,
    ) : GenerationStreamEvent

    data class Complete(
        val image: String,
        val seed: Long?,
        val width: Int,
        val height: Int,
        val channels: Int,
        val format: String,
    ) : GenerationStreamEvent

    data class Error(val message: String) : GenerationStreamEvent
}

internal object GenerationStreamParser {
    fun parseLine(line: String): GenerationStreamEvent {
        if (!line.startsWith("data: ")) return GenerationStreamEvent.Ignore
        val data = line.substring(6).trim()
        if (data == "[DONE]") return GenerationStreamEvent.Done

        val message = JSONObject(data)
        return when (message.optString("type")) {
            "progress" -> {
                val step = message.optInt("step")
                val totalSteps = message.optInt("total_steps")
                GenerationStreamEvent.Progress(
                    progress = step.toFloat() / totalSteps,
                    step = step,
                    totalSteps = totalSteps,
                    image = message.optString("image"),
                    format = message.optString("format", "raw"),
                )
            }

            "complete" -> GenerationStreamEvent.Complete(
                image = message.optString("image"),
                seed = message.optLong("seed", -1).takeIf { it != -1L },
                width = message.optInt("width", 512),
                height = message.optInt("height", 512),
                channels = message.optInt("channels", 3),
                format = message.optString("format", "raw"),
            )

            "error" -> GenerationStreamEvent.Error(message.optString("message", "unknown error"))

            else -> GenerationStreamEvent.Ignore
        }
    }
}
