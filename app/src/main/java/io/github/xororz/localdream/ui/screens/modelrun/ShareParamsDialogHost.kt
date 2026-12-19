package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import io.github.xororz.localdream.ui.components.ImportParametersDialog
import io.github.xororz.localdream.ui.components.ShareParamsFlow
import io.github.xororz.localdream.utils.ParamShareField

/**
 * Hosts the parameter-share dialog for the run screen. Renders nothing while
 * no share source is open; every piece of state comes from [state].
 */
@Composable
internal fun ShareParamsDialogHost(
    state: ShareParamsState,
    onUseBase64Changed: (Boolean) -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit,
) {
    state.shareSourceParams?.let { source ->
        ShareParamsFlow(
            source = source,
            modelId = state.shareSourceModelId,
            useBase64Initial = state.useBase64,
            onUseBase64Changed = onUseBase64Changed,
            onCopied = onCopied,
            onDismiss = onDismiss,
        )
    }
}

/**
 * Hosts the import dialog for shared parameters found on the clipboard.
 * Renders nothing while no import is pending.
 */
@Composable
internal fun ImportSharedParamsDialogHost(
    state: ShareParamsState,
    onClearClipboardChanged: (Boolean) -> Unit,
    onApply: (Set<ParamShareField>, Boolean) -> Unit,
    onDismiss: (Boolean) -> Unit,
) {
    state.pendingImport?.let { imported ->
        ImportParametersDialog(
            imported = imported,
            clearClipboardInitial = state.clearClipboardOnImport,
            onClearClipboardChanged = onClearClipboardChanged,
            onApply = onApply,
            onDismiss = onDismiss,
        )
    }
}
