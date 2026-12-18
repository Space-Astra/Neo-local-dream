package io.github.xororz.localdream.ui.screens.modelrun

/** File under filesDir carrying an upscaled result from UpscaleScreen into UltraFix. */
const val ULTRAFIX_PENDING_FILE = "ultrafix_pending.png"

/**
 * What the run screen should do when opened from a global-gallery item or
 * handed an upscaled image from the standalone Upscale screen.
 */
enum class GalleryRunAction(val wire: String) {
    NONE("none"),
    REPRODUCE("reproduce"),
    EDIT("edit"),

    /** Run UltraFix on the image staged in [ULTRAFIX_PENDING_FILE]. */
    ULTRAFIX("ultrafix"),
    ;

    companion object {
        fun fromWire(value: String?): GalleryRunAction = entries.firstOrNull { it.wire == value } ?: NONE
    }
}

/**
 * Gate for the one-shot handoff effect: the run screen must have finished
 * loading its saved preferences/defaults and the request must not have been
 * consumed yet. History-backed actions need a real history id;
 * [GalleryRunAction.ULTRAFIX] takes its payload from the staged file instead.
 */
fun shouldApplyGalleryHandoff(
    action: GalleryRunAction,
    historyId: Long,
    initialized: Boolean,
    alreadyApplied: Boolean,
): Boolean {
    if (!initialized || alreadyApplied || action == GalleryRunAction.NONE) return false
    return action == GalleryRunAction.ULTRAFIX || historyId >= 0L
}
