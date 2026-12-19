package io.github.xororz.localdream.ui.screens.upscale

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.service.BackgroundGenerationService

/** Result-card action gate: an image must be selected and no run may be in flight. */
fun upscaleFabEnabled(hasSelectedImage: Boolean, isUpscaling: Boolean): Boolean = hasSelectedImage && !isUpscaling

/** Local SDXL models that can receive the upscaled result through UltraFix. */
fun downloadedSdxlModels(models: List<Model>): List<Model> = models.filter { it.isDownloaded && it.isSdxl }

/** Connected-device generation endpoint, falling back to the local backend host. */
fun resolveUpscaleBackendHost(remoteGenerationHost: String?): String = remoteGenerationHost ?: BackgroundGenerationService.LOCAL_BACKEND_HOST

/**
 * Screen-scoped state for the upscale session: selected/preloaded image, view
 * transform, compare curtain, run status, dialogs, error banner and the
 * UltraFix handoff picker. Decoding, saving, staging and navigation stay as
 * coroutine side effects in the screen content.
 */
@Stable
class UpscaleSessionStateHolder {
    var selectedImageUri by mutableStateOf<Uri?>(null)
        private set
    var selectedBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var upscaledImageUri by mutableStateOf<Uri?>(null)
        private set
    var upscaledBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var isUpscaling by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    // Curtain comparison of original vs upscaled result (when a result exists).
    var compareMode by mutableStateOf(true)
        private set
    var compareSplit by mutableFloatStateOf(0.5f)
        private set
    var viewTransform by mutableStateOf(UpscaleViewTransform())
        private set

    var showUpscalerDialog by mutableStateOf(false)
        private set

    // Model picker for handing the upscaled result to UltraFix on an SDXL model.
    var showUltrafixModelPicker by mutableStateOf(false)
        private set

    val fabEnabled: Boolean
        get() = upscaleFabEnabled(
            hasSelectedImage = selectedBitmap != null,
            isUpscaling = isUpscaling,
        )

    /** Applies a validated picker/preloaded image and resets the shared viewport framing. */
    fun applySelectedImage(uri: Uri, bitmap: Bitmap) {
        selectedImageUri = uri
        selectedBitmap = bitmap
        viewTransform = UpscaleViewTransform()
    }

    fun clearImage() {
        selectedImageUri = null
        selectedBitmap = null
        viewTransform = UpscaleViewTransform()
    }

    fun onTransform(scale: Float, offsetX: Float, offsetY: Float) {
        viewTransform = UpscaleViewTransform(scale = scale, offsetX = offsetX, offsetY = offsetY)
    }

    fun resetView() {
        viewTransform = UpscaleViewTransform()
    }

    fun onCompareModeChange(enabled: Boolean) {
        compareMode = enabled
    }

    fun onSplitChange(split: Float) {
        compareSplit = split
    }

    fun showError(message: String) {
        errorMessage = message
    }

    fun dismissError() {
        errorMessage = null
    }

    fun requestRunDialog() {
        if (fabEnabled) {
            showUpscalerDialog = true
        }
    }

    fun dismissRunDialog() {
        showUpscalerDialog = false
    }

    fun onUpscalingChange(active: Boolean) {
        isUpscaling = active
    }

    fun onUpscaled(bitmap: Bitmap) {
        upscaledBitmap = bitmap
        resetCompareForNewResult()
    }

    /** A fresh result always starts with the curtain divider centered. */
    fun resetCompareForNewResult() {
        compareSplit = 0.5f
    }

    fun onResultReady(uri: Uri) {
        upscaledImageUri = uri
    }

    /**
     * Resolves the UltraFix handoff gate. Only the available-local-model outcome
     * opens the picker; the screen toasts the two blocked outcomes.
     */
    fun requestUltrafixHandoff(
        isRemote: Boolean,
        hasDownloadedSdxl: () -> Boolean,
    ): UltrafixHandoffDecision {
        val decision = ultrafixHandoffDecision(
            isRemote = isRemote,
            hasDownloadedSdxl = hasDownloadedSdxl,
        )
        if (decision == UltrafixHandoffDecision.OPEN_PICKER) {
            showUltrafixModelPicker = true
        }
        return decision
    }

    fun dismissUltrafixModelPicker() {
        showUltrafixModelPicker = false
    }

    /** Closes the picker and snapshots the result bitmap for the staging coroutine. */
    fun consumeUltrafixResult(): Bitmap? {
        showUltrafixModelPicker = false
        return upscaledBitmap
    }
}
