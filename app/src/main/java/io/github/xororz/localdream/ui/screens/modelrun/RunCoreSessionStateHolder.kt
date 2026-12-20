package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.Resolution

/** One-shot startup state of the run screen session. */
@Immutable
internal data class RunCoreSessionState(
    val galleryHandoffConsumed: Boolean = false,
)

/**
 * Owns the run screen's one-shot gallery / UltraFix handoff claim. The effect
 * in the core host asks the holder before touching any handoff payload, so a
 * request is applied at most once even across recompositions while invalid
 * requests neither mutate state nor consume the pending handoff.
 */
@Stable
internal class RunCoreSessionStateHolder {
    var state by mutableStateOf(RunCoreSessionState())
        private set

    fun claimGalleryHandoff(
        action: GalleryRunAction,
        historyId: Long,
        initialized: Boolean,
    ): Boolean {
        if (!shouldApplyGalleryHandoff(action, historyId, initialized, state.galleryHandoffConsumed)) {
            return false
        }
        state = state.copy(galleryHandoffConsumed = true)
        return true
    }
}

/**
 * Patch-resolution discovery is only meaningful for local-style patch models:
 * CPU models carry their own size table, fixed-canvas families use aspect
 * padding, and DiT models expose free width/height controls.
 */
internal fun shouldScanRunCoreResolutionCatalog(
    runOnCpu: Boolean?,
    usesFixedCanvas: Boolean,
    isDit: Boolean,
): Boolean = runOnCpu == false && !usesFixedCanvas && !isDit

/**
 * Builds the prompt-page resolution picker catalog: the 512 base entry first,
 * then scanned/host patches, keeping the first entry for each dimension pair.
 */
internal fun buildRunCoreResolutionCatalog(
    patchResolutions: List<Resolution>,
    baseResolution: Resolution = Resolution(512, 512),
): List<Resolution> = (listOf(baseResolution) + patchResolutions)
    .distinctBy { "${it.width}x${it.height}" }

/**
 * Remote classic patch models accept the host-advertised resolutions plus the
 * 512 base entry. Fixed-canvas, DiT and CPU models return null so the normal
 * local preference resolution applies; the host catalog is only queried when
 * the remote limit actually applies.
 */
internal fun resolveAllowedRunCoreRemoteSizes(
    isRemote: Boolean,
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    isDit: Boolean,
    hostResolutions: () -> List<Resolution>,
): List<Resolution>? {
    if (!isRemote || usesFixedCanvas || runOnCpu || isDit) return null
    return listOf(Resolution(512, 512)) + hostResolutions()
}
