package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/**
 * Seed quick editor: digit-only draft up to 19 characters. Out-of-Long-range
 * drafts stay visible with the invalid hint but are not committed; the last
 * returned seed can be adopted with one tap.
 */
@Composable
internal fun ParamSheetSeedEditor(
    seed: String,
    returnedSeed: Long?,
    onSeedChange: (String) -> Unit,
) {
    var text by remember { mutableStateOf(seed) }
    val seedTooLarge = paramSheetSeedTooLarge(text)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.random_seed),
            style = MaterialTheme.typography.titleMedium,
        )
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val clean = paramSheetSeedText(raw)
                text = clean
                if (paramSheetSeedShouldCommit(clean)) {
                    onSeedChange(clean)
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = seedTooLarge,
            supportingText = {
                Text(
                    if (seedTooLarge) {
                        stringResource(R.string.param_edit_seed_invalid)
                    } else {
                        stringResource(R.string.param_edit_seed_hint)
                    },
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        )
        if (returnedSeed != null) {
            FilledTonalButton(
                onClick = {
                    val value = returnedSeed.toString()
                    text = value
                    onSeedChange(value)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.use_last_seed, returnedSeed.toString()))
            }
        }
    }
}
