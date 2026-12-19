package io.github.xororz.localdream.service.background

internal enum class GenerationIntentAction {
    START,
    STOP,
}

internal interface GenerationIntentReader {
    fun getStringExtra(key: String): String?

    fun getIntExtra(key: String, defaultValue: Int): Int

    fun getFloatExtra(key: String, defaultValue: Float): Float

    fun getLongExtra(key: String, defaultValue: Long): Long

    fun getBooleanExtra(key: String, defaultValue: Boolean): Boolean

    fun hasExtra(key: String): Boolean
}

internal data class GenerationRequest(
    val prompt: String,
    val negativePrompt: String,
    val steps: Int,
    val cfg: Float,
    val seed: Long?,
    val width: Int,
    val height: Int,
    val effectiveWidth: Int,
    val effectiveHeight: Int,
    val denoiseStrength: Float,
    val useOpenCl: Boolean,
    val scheduler: String,
    val aspectRatio: String,
    val ultrafix: Boolean,
    val ultrafixTileSize: Int,
    val backendHost: String,
    val hasImage: Boolean,
    val hasMask: Boolean,
    val hasReferenceImages: Boolean,
)

internal object GenerationIntentParser {
    fun parseAction(action: String?, stopAction: String): GenerationIntentAction = if (action == stopAction) GenerationIntentAction.STOP else GenerationIntentAction.START

    fun parseRequest(
        prompt: String,
        reader: GenerationIntentReader,
        localBackendHost: String,
    ): GenerationRequest {
        val width = reader.getIntExtra("width", 512)
        val height = reader.getIntExtra("height", 512)
        return GenerationRequest(
            prompt = prompt,
            negativePrompt = reader.getStringExtra("negative_prompt") ?: "",
            steps = reader.getIntExtra("steps", 28),
            cfg = reader.getFloatExtra("cfg", 7f),
            seed = if (reader.hasExtra("seed")) reader.getLongExtra("seed", 0) else null,
            width = width,
            height = height,
            // Effective dimensions = target crop size for SDXL aspect-pad mode,
            // or equal to width/height otherwise. Used for decoding progress
            // previews which the backend already crops to the visible region.
            effectiveWidth = reader.getIntExtra("effective_width", width),
            effectiveHeight = reader.getIntExtra("effective_height", height),
            denoiseStrength = reader.getFloatExtra("denoise_strength", 0.6f),
            useOpenCl = reader.getBooleanExtra("use_opencl", false),
            scheduler = reader.getStringExtra("scheduler") ?: "dpm",
            aspectRatio = reader.getStringExtra("aspect_ratio") ?: "1:1",
            // Ultrafix: tiled img2img repair over an upscaled image. Uses its own
            // base-image file so a pending img2img selection in tmp.txt survives.
            ultrafix = reader.getBooleanExtra("ultrafix", false),
            ultrafixTileSize = reader.getIntExtra("ultrafix_tile_size", 512),
            // Backend to talk to: the local backend by default, or a remote host's
            // generation port when running in connected-device mode.
            backendHost = reader.getStringExtra("backend_host") ?: localBackendHost,
            hasImage = reader.getBooleanExtra("has_image", false),
            hasMask = reader.getBooleanExtra("has_mask", false),
            hasReferenceImages = reader.getBooleanExtra("has_reference_images", false),
        )
    }
}
