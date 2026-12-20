package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.runtime.Composable
import io.github.xororz.localdream.ui.screens.PathData

/** Reference-image strip section of the prompt page, fed from the cleanup image-edit snapshot. */
@Composable
internal fun RunBodyPromptSectionsReferenceStrip(
    editState: RunCleanupImageEditState<Bitmap, Uri, AndroidRect, EditReferenceSelection, PathData>,
    supportsReferenceEditing: Boolean,
    isRunning: Boolean,
    onRemoveBaseImage: () -> Unit,
    onDrawClick: () -> Unit,
    onCreateMaskClick: () -> Unit,
    onEditMaskClick: () -> Unit,
    onClearMask: () -> Unit,
    onRemoveReference: (Int) -> Unit,
    onAddReferencesClick: () -> Unit,
) {
    PromptReferenceStrip(
        visible = editState.isReferenceStripVisible,
        selectedImageUri = editState.selectedImageUri,
        croppedBitmap = editState.croppedBitmap,
        maskBitmap = editState.maskBitmap,
        isInpaintMode = editState.isInpaintMode,
        supportsReferenceEditing = supportsReferenceEditing,
        isRunning = isRunning,
        references = editState.references,
        referencesLoading = editState.referencesLoading,
        onRemoveBaseImage = onRemoveBaseImage,
        onDrawClick = onDrawClick,
        onCreateMaskClick = onCreateMaskClick,
        onEditMaskClick = onEditMaskClick,
        onClearMask = onClearMask,
        onRemoveReference = onRemoveReference,
        onAddReferencesClick = onAddReferencesClick,
    )
}
