package io.github.xororz.localdream.ui.screens.advancedsettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

@Composable
internal fun SeedSection(
    seed: String,
    returnedSeed: Long?,
    onSeedChange: (String) -> Unit,
    onUseLastSeed: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = seed,
            onValueChange = onSeedChange,
            label = { Text(stringResource(R.string.random_seed)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
            ),
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            trailingIcon = {
                if (hasClearableSeed(seed)) {
                    IconButton(onClick = { onSeedChange("") }) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = "clear",
                        )
                    }
                }
            },
        )

        if (returnedSeed != null) {
            FilledTonalButton(
                onClick = onUseLastSeed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.use_last_seed),
                    modifier = Modifier
                        .size(20.dp)
                        .padding(end = 4.dp),
                )
                Text(
                    stringResource(
                        R.string.use_last_seed,
                        returnedSeed.toString(),
                    ),
                )
            }
        }
    }
}
