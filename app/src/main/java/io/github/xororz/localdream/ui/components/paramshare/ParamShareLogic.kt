package io.github.xororz.localdream.ui.components.paramshare

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShare
import io.github.xororz.localdream.utils.ParamShareField
import io.github.xororz.localdream.utils.schedulerDisplayName

// Pure helpers behind the parameter share / reproduce / import dialogs. Kept
// Android-free so field availability, preview formatting and clipboard payload
// assembly stay unit-testable on the JVM.

/** Clipboard label attached to shared parameter payloads. */
internal const val SHARE_CLIPBOARD_LABEL = "Local Dream params"

/** Modes that carry a denoise strength worth sharing. */
internal fun isDenoiseShareableMode(mode: GenerationMode): Boolean = mode == GenerationMode.IMG2IMG ||
    mode == GenerationMode.INPAINT ||
    mode == GenerationMode.ULTRAFIX

/**
 * Fields offered by the share and reproduce dialogs for [params], in display
 * order. Seed is only offered when recorded and denoise only for modes that
 * use it; mode itself is never user-selectable.
 */
internal fun shareableFields(params: GenerationParameters): List<ParamShareField> = buildList {
    add(ParamShareField.PROMPT)
    add(ParamShareField.NEGATIVE_PROMPT)
    add(ParamShareField.STEPS)
    add(ParamShareField.CFG)
    if (params.seed != null) add(ParamShareField.SEED)
    add(ParamShareField.SCHEDULER)
    if (isDenoiseShareableMode(params.mode)) {
        add(ParamShareField.DENOISE_STRENGTH)
    }
}

/** Summary line shown under a field in the share dialog. */
internal fun formatShareFieldPreview(
    field: ParamShareField,
    params: GenerationParameters,
): String? = when (field) {
    ParamShareField.PROMPT -> params.prompt
    ParamShareField.NEGATIVE_PROMPT -> params.negativePrompt
    ParamShareField.STEPS -> params.steps.toString()
    ParamShareField.CFG -> "%.1f".format(params.cfg)
    ParamShareField.SEED -> params.seed?.toString()
    ParamShareField.SCHEDULER -> schedulerDisplayName(params.scheduler)
    ParamShareField.DENOISE_STRENGTH -> "%.2f".format(params.denoiseStrength)
    ParamShareField.MODE -> params.mode.name.lowercase()
}

/** Summary line shown under a field in the reproduce dialog. */
internal fun formatReproduceFieldPreview(
    field: ParamShareField,
    params: GenerationParameters,
): String? = when (field) {
    ParamShareField.PROMPT -> params.prompt
    ParamShareField.NEGATIVE_PROMPT -> params.negativePrompt
    ParamShareField.STEPS -> params.steps.toString()
    ParamShareField.CFG -> "%.1f".format(params.cfg)
    ParamShareField.SEED -> params.seed?.toString()
    ParamShareField.SCHEDULER -> schedulerDisplayName(params.scheduler)
    ParamShareField.DENOISE_STRENGTH -> "%.2f".format(params.denoiseStrength)
    ParamShareField.MODE -> null
}

/** Summary line shown under a field in the import dialog. */
internal fun formatImportedFieldPreview(
    field: ParamShareField,
    imported: ImportedParams,
): String? = when (field) {
    ParamShareField.PROMPT -> imported.prompt
    ParamShareField.NEGATIVE_PROMPT -> imported.negativePrompt
    ParamShareField.STEPS -> imported.steps?.toString()
    ParamShareField.CFG -> imported.cfg?.let { "%.1f".format(it) }
    ParamShareField.SEED -> imported.seed?.toString()
    ParamShareField.SCHEDULER -> schedulerDisplayName(imported.scheduler)
    ParamShareField.DENOISE_STRENGTH -> imported.denoiseStrength?.let { "%.2f".format(it) }
    ParamShareField.MODE -> imported.mode?.name?.lowercase()
}

/** Serializes and encodes the selected fields into the clipboard text payload. */
internal fun buildShareClipboardPayload(
    source: GenerationParameters,
    modelId: String?,
    selectedFields: Set<ParamShareField>,
    useBase64: Boolean,
): String {
    val json = ParamShare.buildJson(source, modelId, selectedFields)
    return ParamShare.encodeForClipboard(json, useBase64)
}
