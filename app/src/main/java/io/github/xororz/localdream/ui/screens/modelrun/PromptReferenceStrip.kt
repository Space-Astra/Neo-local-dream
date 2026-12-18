package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.xororz.localdream.R

/** One native-edit reference image picked by the user (not the base image). */
internal data class EditReferenceSelection(
    val uri: Uri,
    val bitmap: Bitmap,
    val base64: String,
)

/**
 * Prompt-page input-image strip: the base img2img/native-edit image with its
 * draw and inpaint-mask affordances, the mask thumbnail, and native-edit
 * reference thumbnails. Purely presentational with explicit parameters; all
 * state and side effects stay with the screen callbacks.
 */
@Composable
internal fun PromptReferenceStrip(
    visible: Boolean,
    selectedImageUri: Uri?,
    croppedBitmap: Bitmap?,
    maskBitmap: Bitmap?,
    isInpaintMode: Boolean,
    supportsReferenceEditing: Boolean,
    isRunning: Boolean,
    references: List<EditReferenceSelection>,
    referencesLoading: Boolean,
    onRemoveBaseImage: () -> Unit,
    onDrawClick: () -> Unit,
    onCreateMaskClick: () -> Unit,
    onEditMaskClick: () -> Unit,
    onClearMask: () -> Unit,
    onRemoveReference: (Int) -> Unit,
    onAddReferencesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                if (selectedImageUri != null) {
                    Card(
                        modifier = Modifier
                            .size(100.dp),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Box {
                            croppedBitmap?.let { bitmap ->
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(bitmap)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Cropped Image",
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } ?: selectedImageUri?.let { uri ->
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(uri)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Selected Image",
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            IconButton(
                                onClick = onRemoveBaseImage,
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.surface.copy(
                                            alpha = 0.7f,
                                        ),
                                        shape = CircleShape,
                                    )
                                    .align(Alignment.TopEnd),
                            ) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Remove Image",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(
                                onClick = onDrawClick,
                                enabled = !isRunning && croppedBitmap != null,
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.surface.copy(
                                            alpha = 0.7f,
                                        ),
                                        shape = CircleShape,
                                    )
                                    .align(Alignment.TopStart),
                            ) {
                                Icon(
                                    Icons.Default.Draw,
                                    contentDescription = "Draw Image",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            // The base image is always reference 1.
                            if (supportsReferenceEditing) {
                                Text(
                                    "1",
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .background(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                                            CircleShape,
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = selectedImageUri != null && croppedBitmap != null && !isInpaintMode,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally(),
                ) {
                    Row {
                        Spacer(modifier = Modifier.width(12.dp))
                        SmallFloatingActionButton(
                            onClick = onCreateMaskClick,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brush,
                                contentDescription = "Set Mask",
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = selectedImageUri != null && isInpaintMode && maskBitmap != null,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally(),
                ) {
                    Row {
                        Spacer(modifier = Modifier.width(8.dp))
                        Card(
                            onClick = onEditMaskClick,
                            modifier = Modifier.size(100.dp),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Box {
                                maskBitmap?.let { mb ->
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(mb)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Mask Image",
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                IconButton(
                                    onClick = onClearMask,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.surface.copy(
                                                alpha = 0.7f,
                                            ),
                                            shape = CircleShape,
                                        )
                                        .align(Alignment.TopEnd),
                                ) {
                                    Icon(
                                        Icons.Default.Clear,
                                        contentDescription = "Clear Mask",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (supportsReferenceEditing) {
                    // The base image is always reference 1, so the user's
                    // references are numbered after it.
                    val firstNumber = if (selectedImageUri != null) 2 else 1
                    references.forEachIndexed { index, reference ->
                        if (index > 0 || selectedImageUri != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Card(
                            modifier = Modifier.size(100.dp),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Box {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(reference.bitmap)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Reference image ${firstNumber + index}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                                IconButton(
                                    onClick = { onRemoveReference(index) },
                                    enabled = !isRunning,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.surface.copy(
                                                alpha = 0.7f,
                                            ),
                                            shape = CircleShape,
                                        )
                                        .align(Alignment.TopEnd),
                                ) {
                                    Icon(
                                        Icons.Default.Clear,
                                        contentDescription = "Remove reference image",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    "${firstNumber + index}",
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .background(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                                            CircleShape,
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                    // Same affordance as the mask button: a small FAB
                    // after the thumbnails rather than another card.
                    Spacer(modifier = Modifier.width(12.dp))
                    SmallFloatingActionButton(
                        onClick = {
                            if (!isRunning && !referencesLoading) {
                                onAddReferencesClick()
                            }
                        },
                    ) {
                        if (referencesLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = stringResource(
                                    R.string.flux_add_reference,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
