package io.github.xororz.localdream.ui.screens.modelrun

/** What the run screen should do when opened from a global-gallery item. */
enum class GalleryRunAction(val wire: String) {
    NONE("none"),
    REPRODUCE("reproduce"),
    EDIT("edit"),
    ;

    companion object {
        fun fromWire(value: String?): GalleryRunAction = entries.firstOrNull { it.wire == value } ?: NONE
    }
}

/**
 * Gate for the one-shot gallery handoff effect: the run screen must have
 * finished loading its saved preferences/defaults, the request must not have
 * been consumed yet, and the action must reference a real history id.
 */
fun shouldApplyGalleryHandoff(
    action: GalleryRunAction,
    historyId: Long,
    initialized: Boolean,
    alreadyApplied: Boolean,
): Boolean = initialized &&
    !alreadyApplied &&
    action != GalleryRunAction.NONE &&
    historyId >= 0L
