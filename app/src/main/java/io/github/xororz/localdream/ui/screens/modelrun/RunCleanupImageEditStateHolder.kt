package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Immutable snapshot of the run screen's prompt image-edit slice: the base
 * image and its crop/mask/drawing overlays, the native-edit reference set and
 * the editor dialog flags. Image, URI, rectangle, reference and path types are
 * generic so the holder stays plain JVM unit-testable.
 */
@Immutable
data class RunCleanupImageEditState<TImage, TUri, TRect, TRef, TPath>(
    val selectedImageUri: TUri? = null,
    val base64EncodeDone: Boolean = false,
    val hasOriginalImageForStitch: Boolean = false,
    val croppedBitmap: TImage? = null,
    val drawingOverlayBitmap: TImage? = null,
    val maskBitmap: TImage? = null,
    val isInpaintMode: Boolean = false,
    val savedPathHistory: List<TPath>? = null,
    val savedMaskInverted: Boolean = false,
    val cropRect: TRect? = null,
    val showCropScreen: Boolean = false,
    val imageUriForCrop: TUri? = null,
    val showInpaintScreen: Boolean = false,
    val showDrawScreen: Boolean = false,
    val references: List<TRef> = emptyList(),
    val referencesLoading: Boolean = false,
    val showReferenceEditMenu: Boolean = false,
) {
    /** A base image is selected, even while its upload payload is still encoding. */
    val hasSelectedImage: Boolean get() = selectedImageUri != null

    /** The base image file is decoded, padded and ready to upload. */
    val canUploadBaseImage: Boolean get() = selectedImageUri != null && base64EncodeDone

    /** Inpaint may only be requested once the mask is active and present. */
    val hasActiveMask: Boolean get() = isInpaintMode && maskBitmap != null

    val hasEditReferences: Boolean get() = references.isNotEmpty()

    /** Mirrors [PromptReferenceStrip] visibility: ready base, references or decoding. */
    val isReferenceStripVisible: Boolean
        get() = canUploadBaseImage || hasEditReferences || referencesLoading

    val hasCroppedImage: Boolean get() = croppedBitmap != null

    val canEditMask: Boolean get() = croppedBitmap != null && maskBitmap != null

    val canAddReferences: Boolean get() = !referencesLoading
}

/**
 * Owns the prompt image-edit coordination state for the run screen. All
 * transitions are synchronous state updates; filesystem, bitmap decoding and
 * toasts stay in [RunCleanupImageEditActions.kt], which calls into this holder.
 * [referenceUri] projects a stored reference to its source URI for de-duping
 * newly picked references without baking Android types into the holder.
 */
@Stable
class RunCleanupImageEditStateHolder<TImage, TUri, TRect, TRef, TPath>(
    private val referenceUri: (TRef) -> TUri,
) {
    var state by mutableStateOf(
        RunCleanupImageEditState<TImage, TUri, TRect, TRef, TPath>(),
    )
        private set

    // --- Crop flow -----------------------------------------------------------

    /** Opens the crop editor for a newly picked base image, keeping the current one until confirm. */
    fun beginCrop(uri: TUri) {
        state = state.copy(showCropScreen = true, imageUriForCrop = uri)
    }

    /**
     * The crop editor confirmed: the picked URI becomes the selected base and
     * the screen starts preparing it for upload. Returns the URI the payload
     * must be decoded from so callers never race a later picker action.
     */
    fun acceptCrop(): TUri? {
        val sourceUri = state.imageUriForCrop
        state = state.copy(
            showCropScreen = false,
            imageUriForCrop = null,
            selectedImageUri = sourceUri,
            hasOriginalImageForStitch = true,
        )
        return sourceUri
    }

    /** Backing out of the crop editor discards the pending pick and clears the selection. */
    fun cancelCrop() {
        state = state.copy(
            showCropScreen = false,
            imageUriForCrop = null,
            selectedImageUri = null,
            hasOriginalImageForStitch = false,
        )
    }

    /** A new crop/convert supersedes the previous upload payload while it is prepared. */
    fun beginEncodingBaseImage() {
        state = state.copy(base64EncodeDone = false)
    }

    /** The cropped, scaled bitmap is ready to display; any old drawing overlay is stale. */
    fun onCropImageReady(bitmap: TImage, rect: TRect) {
        state = state.copy(
            cropRect = rect,
            croppedBitmap = bitmap,
            drawingOverlayBitmap = null,
        )
    }

    /** Crop/convert preparation failed after the base was optimistically selected. */
    fun onCropFailed() {
        state = state.copy(
            selectedImageUri = null,
            croppedBitmap = null,
            drawingOverlayBitmap = null,
            cropRect = null,
            hasOriginalImageForStitch = false,
        )
    }

    /** The upload payload was written to its scratch file. */
    fun markBaseImageEncoded() {
        state = state.copy(base64EncodeDone = true)
    }

    // --- Result/history bitmap to img2img ------------------------------------

    /** A result/history bitmap is about to replace the current upload source. */
    fun beginReplacingWithImg2img() {
        state = state.copy(base64EncodeDone = false)
    }

    /** The converted bitmap and synthetic scratch-file URI are ready to use. */
    fun onImg2imgImageReady(uri: TUri, bitmap: TImage, rect: TRect) {
        state = state.copy(
            croppedBitmap = bitmap,
            drawingOverlayBitmap = null,
            cropRect = rect,
            selectedImageUri = uri,
            hasOriginalImageForStitch = false,
            base64EncodeDone = true,
        )
    }

    /** Conversion failed, so nothing selectable must remain. */
    fun onImg2imgFailed() {
        state = state.copy(
            base64EncodeDone = false,
            selectedImageUri = null,
            croppedBitmap = null,
            drawingOverlayBitmap = null,
            cropRect = null,
            hasOriginalImageForStitch = false,
        )
    }

    // --- Inpaint mask --------------------------------------------------------

    /** Opens the mask editor; an existing mask is only needed when editing it. */
    fun openInpaintEditor(requireExistingMask: Boolean = false): Boolean {
        if (state.croppedBitmap == null) return false
        if (requireExistingMask && state.maskBitmap == null) return false
        state = state.copy(showInpaintScreen = true)
        return true
    }

    fun cancelInpaintEditor() {
        state = state.copy(showInpaintScreen = false)
    }

    /** Stores the mask returned by the editor while its scratch payload is written. */
    fun acceptInpaint(mask: TImage, pathHistory: List<TPath>, maskInverted: Boolean) {
        state = state.copy(
            showInpaintScreen = false,
            isInpaintMode = true,
            maskBitmap = mask,
            savedPathHistory = pathHistory,
            savedMaskInverted = maskInverted,
        )
    }

    /** Writing the inpaint mask payload failed; drop the unusable mask. */
    fun onInpaintFailed() {
        state = state.copy(
            isInpaintMode = false,
            maskBitmap = null,
            savedPathHistory = null,
            savedMaskInverted = false,
        )
    }

    /** Clearing the mask keeps the base image, crop and drawing overlay intact. */
    fun clearMask() {
        state = state.copy(
            maskBitmap = null,
            isInpaintMode = false,
            savedPathHistory = null,
            savedMaskInverted = false,
        )
    }

    // --- Drawing overlay -----------------------------------------------------

    /** Opens the drawing editor only when a cropped base image is available. */
    fun openDrawEditor(): Boolean {
        if (state.croppedBitmap == null) return false
        state = state.copy(showDrawScreen = true)
        return true
    }

    fun cancelDrawEditor() {
        state = state.copy(showDrawScreen = false)
    }

    /** Stores the sketched base and merged drawing layer after the payload is written. */
    fun onDrawingSaved(sketchedBitmap: TImage, drawingLayer: TImage) {
        state = state.copy(
            croppedBitmap = sketchedBitmap,
            drawingOverlayBitmap = drawingLayer,
            showDrawScreen = false,
        )
    }

    // --- Native-edit references ---------------------------------------------

    fun openReferenceEditMenu() {
        state = state.copy(showReferenceEditMenu = true)
    }

    fun dismissReferenceEditMenu() {
        state = state.copy(showReferenceEditMenu = false)
    }

    /**
     * Filters picked URIs against the existing reference set and claims the
     * decoding slot. Returns the URIs to decode in order, or null when there is
     * nothing new or a decode is already running.
     */
    fun beginAddingReferences(uris: List<TUri>): List<TUri>? {
        val existing = state.references.map(referenceUri).toSet()
        val selected = uris.distinct().filterNot { it in existing }
        if (selected.isEmpty() || state.referencesLoading) return null
        state = state.copy(referencesLoading = true)
        return selected
    }

    /** Appends decoded references in selection order, preserving earlier rounds. */
    fun appendReferences(added: List<TRef>) {
        if (added.isEmpty()) return
        state = state.copy(references = state.references + added)
    }

    fun finishAddingReferences() {
        state = state.copy(referencesLoading = false)
    }

    /** Ignores out-of-range indices so a stale thumbnail click is harmless. */
    fun removeReferenceAt(index: Int) {
        if (index !in state.references.indices) return
        state = state.copy(
            references = state.references.filterIndexed { i, _ -> i != index },
        )
    }

    // --- Cleanup -------------------------------------------------------------

    /**
     * Drops the base image, mask and drawing state while keeping native-edit
     * references, which are independent of the base image and its canvas.
     */
    fun clearBaseImage() {
        state = state.copy(
            selectedImageUri = null,
            croppedBitmap = null,
            drawingOverlayBitmap = null,
            maskBitmap = null,
            isInpaintMode = false,
            cropRect = null,
            savedPathHistory = null,
            savedMaskInverted = false,
            base64EncodeDone = false,
            hasOriginalImageForStitch = false,
        )
    }

    /** Full img2img cleanup also discards the native-edit reference set. */
    fun clearImg2imgState() {
        clearBaseImage()
        state = state.copy(references = emptyList())
    }

    /**
     * DiT base images are cropped to the exact output size, so a canvas change
     * invalidates the base image and its mask; references stay. Returns true
     * when the base image was cleared.
     */
    fun clearBaseImageIfCanvasChanged(
        isDit: Boolean,
        baseWidth: Int?,
        baseHeight: Int?,
        canvasWidth: Int,
        canvasHeight: Int,
    ): Boolean {
        if (!isDit || state.croppedBitmap == null) return false
        if (baseWidth == null || baseHeight == null) return false
        if (baseWidth == canvasWidth && baseHeight == canvasHeight) return false
        clearBaseImage()
        return true
    }
}
