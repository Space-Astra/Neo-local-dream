package io.github.xororz.localdream.ui.components.paramshare

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.GenerationParameters

// Full share flow for a set of generation parameters: field selection
// dialog, clipboard payload, confirmation toast. Shared by the model run
// screen and the global history screen.
@Composable
internal fun ShareParamsFlowContent(
    source: GenerationParameters,
    modelId: String?,
    useBase64Initial: Boolean,
    onUseBase64Changed: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onCopied: () -> Unit = {},
) {
    val context = LocalContext.current
    val msgShareCopied = stringResource(R.string.share_copied)

    val available = remember(source) { shareableFields(source) }
    ShareParametersDialogContent(
        availableFields = available,
        fieldPreview = { field -> formatShareFieldPreview(field, source) },
        useBase64Initial = useBase64Initial,
        onUseBase64Changed = onUseBase64Changed,
        onConfirm = { selectedFields, useBase64 ->
            val payload = buildShareClipboardPayload(
                source = source,
                modelId = modelId,
                selectedFields = selectedFields,
                useBase64 = useBase64,
            )
            val clipboard =
                context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(
                ClipData.newPlainText(SHARE_CLIPBOARD_LABEL, payload),
            )
            Toast.makeText(context, msgShareCopied, Toast.LENGTH_SHORT).show()
            onCopied()
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}
