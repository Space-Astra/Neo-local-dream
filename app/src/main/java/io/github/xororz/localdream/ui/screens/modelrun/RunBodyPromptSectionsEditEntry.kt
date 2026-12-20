package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/**
 * Image-edit entry for the prompt header: a plain img2img picker or, for
 * native edit models, one entry whose menu chooses between adding a base image
 * and adding reference images.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RunBodyPromptSectionsEditEntry(
    mode: PromptEditEntryMode,
    showReferenceEditMenu: Boolean,
    canAddReferences: Boolean,
    onOpenReferenceEditMenu: () -> Unit,
    onDismissReferenceEditMenu: () -> Unit,
    onSelectImageClick: () -> Unit,
    onAddEditReferencesClick: () -> Unit,
) {
    if (mode != PromptEditEntryMode.HIDDEN) {
        val usesReferenceMenu = mode == PromptEditEntryMode.REFERENCE_MENU
        Box {
            TextButton(
                onClick = {
                    if (usesReferenceMenu) {
                        onOpenReferenceEditMenu()
                    } else {
                        onSelectImageClick()
                    }
                },
                contentPadding = PaddingValues(
                    horizontal = 8.dp,
                    vertical = 8.dp,
                ),
            ) {
                Text(
                    if (usesReferenceMenu) {
                        stringResource(R.string.flux_edit)
                    } else {
                        "img2img"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(end = 4.dp),
                )
                Icon(
                    Icons.Default.Image,
                    contentDescription = "select image",
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = showReferenceEditMenu,
                onDismissRequest = onDismissReferenceEditMenu,
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.flux_base_image)) },
                    leadingIcon = {
                        Icon(Icons.Default.Image, contentDescription = null)
                    },
                    onClick = {
                        onDismissReferenceEditMenu()
                        onSelectImageClick()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(stringResource(R.string.flux_reference_images))
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                        )
                    },
                    enabled = canAddReferences,
                    onClick = {
                        onDismissReferenceEditMenu()
                        onAddEditReferencesClick()
                    },
                )
            }
        }
    }
}
