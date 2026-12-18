package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/** Reasons UltraFix cannot start with the current model / prompt settings. */
enum class UltrafixBlocker {
    NOT_SDXL,
    IMG2IMG_DISABLED,
    CFG_NOT_ONE,
}

@Immutable
data class UltrafixReadiness(val blockers: List<UltrafixBlocker> = emptyList()) {
    /** True when the model-level prerequisites are met and the import flow can open. */
    val canRunInline: Boolean get() = blockers.isEmpty()

    /**
     * Only a CFG mismatch can be fixed from the run screen without reloading
     * the backend; the other blockers need a different model or a restart.
     */
    val canApplyRecommended: Boolean
        get() = blockers.isNotEmpty() && blockers.all { it == UltrafixBlocker.CFG_NOT_ONE }
}

fun evaluateUltrafixReadiness(isSdxl: Boolean, useImg2img: Boolean, cfg: Float): UltrafixReadiness {
    val blockers = buildList {
        if (!isSdxl) add(UltrafixBlocker.NOT_SDXL)
        if (!useImg2img) add(UltrafixBlocker.IMG2IMG_DISABLED)
        if (cfg != 1f) add(UltrafixBlocker.CFG_NOT_ONE)
    }
    return UltrafixReadiness(blockers)
}

/**
 * Explains why the explicit UltraFix import entry cannot start yet. When the
 * only blocker is CFG, offers a one-tap "apply recommended settings" action
 * that sets CFG to 1.0 and continues into the import dialog.
 */
@Composable
internal fun UltrafixGuidanceDialog(
    readiness: UltrafixReadiness,
    currentCfg: Float,
    onApplyRecommended: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Info, contentDescription = null) },
        title = { Text(stringResource(R.string.ultrafix_unavailable_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                readiness.blockers.forEach { blocker ->
                    Row(
                        modifier = Modifier.padding(end = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = when (blocker) {
                                UltrafixBlocker.NOT_SDXL -> stringResource(
                                    R.string.ultrafix_blocker_not_sdxl,
                                )

                                UltrafixBlocker.IMG2IMG_DISABLED -> stringResource(
                                    R.string.ultrafix_blocker_img2img,
                                )

                                UltrafixBlocker.CFG_NOT_ONE -> stringResource(
                                    R.string.ultrafix_blocker_cfg,
                                    formatCfgValue(currentCfg),
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (readiness.canApplyRecommended) {
                Button(onClick = onApplyRecommended) {
                    Text(stringResource(R.string.ultrafix_apply_recommended))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        },
    )
}
