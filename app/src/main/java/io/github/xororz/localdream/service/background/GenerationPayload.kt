package io.github.xororz.localdream.service.background

internal object GenerationPayload {
    fun build(
        request: GenerationRequest,
        showDiffusionProcess: Boolean,
        showDiffusionStride: Int,
        attachments: GenerationAttachments,
    ): Map<String, Any> = buildMap {
        put("prompt", request.prompt)
        put("negative_prompt", request.negativePrompt)
        put("steps", request.steps)
        put("cfg", request.cfg)
        // Per-step previews come back as base64 JPEG (tiny) instead of
        // raw RGB; the final image stays raw (lossless, loopback-cheap).
        put("preview_format", "jpeg")
        put("width", request.width)
        put("height", request.height)
        put("denoise_strength", request.denoiseStrength)
        put("use_opencl", request.useOpenCl)
        put("scheduler", request.scheduler)
        // Ultrafix never streams previews: each one would tile-decode
        // the full image (the backend rejects it as well).
        put("show_diffusion_process", if (request.ultrafix) false else showDiffusionProcess)
        put("show_diffusion_stride", showDiffusionStride)
        if (request.ultrafix) {
            put("ultrafix", true)
            put("tile_size", request.ultrafixTileSize)
            // The result is 4x-class resolution; raw RGB would be a
            // ~67 MB base64 payload at 4096x4096. It is persisted as
            // JPEG by the history manager anyway.
            put("output_format", "jpeg")
        } else {
            put("aspect_ratio", request.aspectRatio)
        }
        request.seed?.let { put("seed", it) }
        attachments.image?.let { put("image", it) }
        attachments.mask?.let { put("mask", it) }
        attachments.referenceImages?.let { put("reference_images", it) }
    }
}
