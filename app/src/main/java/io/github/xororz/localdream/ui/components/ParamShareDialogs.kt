package io.github.xororz.localdream.ui.components

import androidx.compose.runtime.Composable
import io.github.xororz.localdream.ui.components.paramshare.ImportParametersDialogContent
import io.github.xororz.localdream.ui.components.paramshare.ReproduceParametersDialogContent
import io.github.xororz.localdream.ui.components.paramshare.ShareParametersDialogContent
import io.github.xororz.localdream.ui.components.paramshare.ShareParamsFlowContent
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShareField

@Composable
fun ShareParametersDialog(
    availableFields: List<ParamShareField>,
    fieldPreview: (ParamShareField) -> String?,
    useBase64Initial: Boolean,
    onUseBase64Changed: (Boolean) -> Unit,
    onConfirm: (selected: Set<ParamShareField>, useBase64: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ShareParametersDialogContent(
        availableFields = availableFields,
        fieldPreview = fieldPreview,
        useBase64Initial = useBase64Initial,
        onUseBase64Changed = onUseBase64Changed,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
fun ReproduceParametersDialog(
    params: GenerationParameters,
    onApply: (selected: Set<ParamShareField>) -> Unit,
    onDismiss: () -> Unit,
) {
    ReproduceParametersDialogContent(params = params, onApply = onApply, onDismiss = onDismiss)
}

@Composable
fun ImportParametersDialog(
    imported: ImportedParams,
    clearClipboardInitial: Boolean,
    onClearClipboardChanged: (Boolean) -> Unit,
    onApply: (selected: Set<ParamShareField>, clearClipboard: Boolean) -> Unit,
    onDismiss: (clearClipboard: Boolean) -> Unit,
) {
    ImportParametersDialogContent(
        imported = imported,
        clearClipboardInitial = clearClipboardInitial,
        onClearClipboardChanged = onClearClipboardChanged,
        onApply = onApply,
        onDismiss = onDismiss,
    )
}

// Full share flow for a set of generation parameters: field selection
// dialog, clipboard payload, confirmation toast. Shared by the model run
// screen and the global history screen.
@Composable
fun ShareParamsFlow(
    source: GenerationParameters,
    modelId: String?,
    useBase64Initial: Boolean,
    onUseBase64Changed: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onCopied: () -> Unit = {},
) {
    ShareParamsFlowContent(
        source = source,
        modelId = modelId,
        useBase64Initial = useBase64Initial,
        onUseBase64Changed = onUseBase64Changed,
        onDismiss = onDismiss,
        onCopied = onCopied,
    )
}
