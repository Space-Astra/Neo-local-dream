package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState

@Composable
internal fun FeatureSettingsSection(
    featureState: SettingsFeatureStateHolder,
    dictionaryState: DictionaryState,
    tagImportInProgress: Boolean,
    onImportMainCsv: () -> Unit,
    onImportTranslationCsv: () -> Unit,
    onClearMainCsv: () -> Unit,
    onClearTranslationCsv: () -> Unit,
) {
    Column {
        SectionHeader(
            icon = Icons.Default.Tune,
            title = stringResource(R.string.feature_settings),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            SwitchSettingRow(
                title = "img2img",
                description = stringResource(R.string.img2img_hint),
                checked = featureState.useImg2img,
                onCheckedChange = { featureState.updateUseImg2img(it) },
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SwitchSettingRow(
                title = stringResource(R.string.show_process),
                description = stringResource(R.string.show_process_hint),
                checked = featureState.showProcess,
                onCheckedChange = { featureState.updateShowProcess(it) },
            )
            AnimatedVisibility(visible = featureState.showProcess) {
                Column {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.preview_stride),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            pluralStringResource(
                                R.plurals.preview_stride_hint,
                                featureState.previewStride.toInt(),
                                featureState.previewStride.toInt(),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = featureState.previewStride,
                            onValueChange = { featureState.updatePreviewStride(it) },
                            onValueChangeFinished = { featureState.commitPreviewStride() },
                            valueRange = PREVIEW_STRIDE_MIN..PREVIEW_STRIDE_MAX,
                            steps = PREVIEW_STRIDE_STEPS,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SwitchSettingRow(
                title = stringResource(R.string.capture_logs),
                description = stringResource(R.string.capture_logs_hint),
                checked = featureState.captureLogs,
                onCheckedChange = { featureState.updateCaptureLogs(it) },
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SwitchSettingRow(
                title = stringResource(R.string.tag_autocomplete),
                description = stringResource(R.string.tag_autocomplete_hint),
                checked = featureState.enableTagAutocomplete,
                onCheckedChange = { featureState.updateEnableTagAutocomplete(it) },
            )
            AnimatedVisibility(visible = featureState.enableTagAutocomplete) {
                Column {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    TagDictionarySettings(
                        dictionaryState = dictionaryState,
                        importInProgress = tagImportInProgress,
                        onImportMainCsv = onImportMainCsv,
                        onImportTranslationCsv = onImportTranslationCsv,
                        onClearMainCsv = onClearMainCsv,
                        onClearTranslationCsv = onClearTranslationCsv,
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SwitchSettingRow(
                title = stringResource(R.string.sdxl_lowram),
                description = stringResource(R.string.sdxl_lowram_hint),
                checked = featureState.sdxlLowRam,
                onCheckedChange = { featureState.updateSdxlLowRam(it) },
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SwitchSettingRow(
                title = stringResource(R.string.anima_lowram),
                description = stringResource(R.string.anima_lowram_hint),
                checked = featureState.animaLowRam,
                onCheckedChange = { featureState.updateAnimaLowRam(it) },
            )
            AnimatedVisibility(visible = featureState.animaLowRam) {
                Column {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SwitchSettingRow(
                        title = stringResource(R.string.anima_seq_dit),
                        description = stringResource(R.string.anima_seq_dit_hint),
                        checked = featureState.animaSeqDit,
                        onCheckedChange = { featureState.updateAnimaSeqDit(it) },
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SwitchSettingRow(
                title = stringResource(R.string.listen_on_all_addresses),
                description = stringResource(R.string.listen_on_all_addresses_hint),
                checked = featureState.listenOnAllAddresses,
                onCheckedChange = { featureState.updateListenOnAllAddresses(it) },
            )
        }
    }
}
