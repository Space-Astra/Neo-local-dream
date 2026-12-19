package io.github.xororz.localdream.ui.screens.customdit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.ui.screens.DitSlotSource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DitComponentSlotRow(
    title: String,
    source: DitSlotSource?,
    matchingShared: List<SharedBlobRecord>,
    onPickLocal: () -> Unit,
    onPickShared: (SharedBlobRecord) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            val summary = when (source) {
                is DitSlotSource.LocalUri -> source.displayName

                is DitSlotSource.SharedBlob -> stringResource(
                    R.string.custom_dit_reusing_shared,
                    source.record.sharedKey,
                    AssetInventoryRepository.formatBytes(source.record.sizeBytes),
                )

                null -> stringResource(R.string.custom_dit_not_selected)
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = if (source != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            OutlinedButton(
                onClick = onPickLocal,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.custom_dit_pick_file))
            }
            if (matchingShared.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    matchingShared.forEach { blob ->
                        FilterChip(
                            selected = CustomDitModelRules.isSharedBlobSelected(source, blob.sharedKey),
                            onClick = { onPickShared(blob) },
                            label = { Text(blob.sharedKey) },
                        )
                    }
                }
            }
        }
    }
}
