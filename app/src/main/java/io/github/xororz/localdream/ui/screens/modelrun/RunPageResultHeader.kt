package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/** Title row of the result card with favorite, report, upscale, UltraFix and save actions. */
@Composable
internal fun RunPageResultHeader(
    currentBitmap: Bitmap?,
    isFavorite: Boolean?,
    showReportButton: Boolean,
    showUpscaleButton: Boolean,
    upscaleEnabled: Boolean,
    showUltrafixButton: Boolean,
    ultrafixEnabled: Boolean,
    onFavoriteClick: () -> Unit,
    onReportClick: () -> Unit,
    onUpscaleClick: () -> Unit,
    onUltrafixClick: () -> Unit,
    onSaveClick: (Bitmap) -> Unit,
) {
    val actions = deriveResultQuickActionsState(
        hasBitmap = currentBitmap != null,
        isFavorite = isFavorite,
        showReportButton = showReportButton,
        showUpscaleButton = showUpscaleButton,
        upscaleEnabled = upscaleEnabled,
        showUltrafixButton = showUltrafixButton,
        ultrafixEnabled = ultrafixEnabled,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.result_tab),
            style = MaterialTheme.typography.titleMedium,
        )
        if (actions != null && currentBitmap != null) {
            val bitmap: Bitmap = currentBitmap
            Row(
                horizontalArrangement = Arrangement.spacedBy(
                    8.dp,
                ),
            ) {
                if (actions.showFavorite) {
                    FilledTonalIconButton(
                        onClick = onFavoriteClick,
                    ) {
                        Icon(
                            imageVector = if (isFavorite == true) {
                                Icons.Default.Favorite
                            } else {
                                Icons.Default.FavoriteBorder
                            },
                            contentDescription = "toggle favorite",
                        )
                    }
                }

                if (actions.showReport) {
                    FilledTonalIconButton(
                        onClick = onReportClick,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Report,
                            contentDescription = "report inappropriate content",
                        )
                    }
                }

                if (actions.showUpscale) {
                    FilledTonalIconButton(
                        onClick = onUpscaleClick,
                        enabled = actions.upscaleEnabled,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = "upscale image",
                        )
                    }
                }

                if (actions.showUltrafix) {
                    FilledTonalIconButton(
                        onClick = onUltrafixClick,
                        enabled = actions.ultrafixEnabled,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "ultrafix image",
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = { onSaveClick(bitmap) },
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = "save image",
                    )
                }
            }
        }
    }
}
