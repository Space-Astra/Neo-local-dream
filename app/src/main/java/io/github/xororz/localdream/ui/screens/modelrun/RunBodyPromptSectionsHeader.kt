package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

/** Header of the prompt settings card: section title plus image-edit and advanced entries. */
@Composable
internal fun RunBodyPromptSectionsHeader(
    useImg2img: Boolean,
    supportsReferenceEditing: Boolean,
    showReferenceEditMenu: Boolean,
    canAddReferences: Boolean,
    onOpenReferenceEditMenu: () -> Unit,
    onDismissReferenceEditMenu: () -> Unit,
    onSelectImageClick: () -> Unit,
    onAddEditReferencesClick: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.prompt_settings),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RunBodyPromptSectionsEditEntry(
                mode = resolvePromptEditEntryMode(
                    useImg2img = useImg2img,
                    supportsReferenceEditing = supportsReferenceEditing,
                ),
                showReferenceEditMenu = showReferenceEditMenu,
                canAddReferences = canAddReferences,
                onOpenReferenceEditMenu = onOpenReferenceEditMenu,
                onDismissReferenceEditMenu = onDismissReferenceEditMenu,
                onSelectImageClick = onSelectImageClick,
                onAddEditReferencesClick = onAddEditReferencesClick,
            )
            RunBodyPromptSectionsAdvancedEntry(
                onOpenAdvancedSettings = onOpenAdvancedSettings,
            )
        }
    }
}
