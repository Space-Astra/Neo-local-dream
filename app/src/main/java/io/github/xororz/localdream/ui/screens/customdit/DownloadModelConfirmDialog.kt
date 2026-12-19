package io.github.xororz.localdream.ui.screens.customdit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.Model

/** Confirmation dialog for downloading a model, with optional variant selection. */
@Composable
internal fun DownloadModelConfirmDialogContent(
    model: Model,
    isAnotherDownloadActive: Boolean,
    onConfirm: (variantKey: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val variants = remember(model) { model.availableVariants.values.toList() }
    var chosenVariantKey by remember(model.id) { mutableStateOf(model.selectedVariantKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isAnotherDownloadActive) R.string.download_enqueue_title else R.string.download_model,
                ),
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (isAnotherDownloadActive) {
                            R.string.download_enqueue_hint
                        } else {
                            R.string.download_model_hint
                        },
                        model.name,
                    ),
                )

                if (variants.size > 1) {
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.download_variant_picker_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    variants.forEach { variant ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = chosenVariantKey == variant.key,
                                onClick = { chosenVariantKey = variant.key },
                            )
                            Column(modifier = Modifier.padding(start = 4.dp)) {
                                Text(
                                    text = variant.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                val sizeText = variant.approximateSize ?: model.approximateSize
                                Text(
                                    text = sizeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val overrideKey = if (variants.size > 1) chosenVariantKey else null
                    onConfirm(overrideKey)
                },
            ) {
                Text(
                    stringResource(
                        if (isAnotherDownloadActive) R.string.download_enqueue_action else R.string.confirm,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
