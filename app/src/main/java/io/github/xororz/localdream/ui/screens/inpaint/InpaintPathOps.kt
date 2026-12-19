package io.github.xororz.localdream.ui.screens.inpaint

import io.github.xororz.localdream.ui.screens.PathData
import io.github.xororz.localdream.ui.screens.ToolMode

/** Restores the brush mode from prefs, falling back to BRUSH for missing or unknown values. */
fun toolModeFromName(name: String?): ToolMode = ToolMode.entries.firstOrNull { it.name == name } ?: ToolMode.BRUSH

/** Returns a copy of [paths] with every brush stroke recolored; eraser strokes are untouched. */
fun recolorBrushPaths(paths: List<PathData>, newColor: Int): List<PathData> = paths.map { path ->
    if (path.mode == ToolMode.BRUSH) path.copy(color = newColor) else path
}

/** Appends a finished stroke and invalidates the redo branch. */
fun addInpaintPath(
    paths: MutableList<PathData>,
    redoStack: MutableList<PathData>,
    path: PathData,
) {
    paths.add(path)
    redoStack.clear()
}

/** Moves the newest stroke onto [redoStack]; returns the undone stroke or null when empty. */
fun undoInpaintPath(
    paths: MutableList<PathData>,
    redoStack: MutableList<PathData>,
): PathData? {
    if (paths.isEmpty()) return null
    val lastPath = paths.removeAt(paths.lastIndex)
    redoStack.add(lastPath)
    return lastPath
}

/** Replays the newest redo stroke back onto [paths]; returns it or null when empty. */
fun redoInpaintPath(
    paths: MutableList<PathData>,
    redoStack: MutableList<PathData>,
): PathData? {
    if (redoStack.isEmpty()) return null
    val pathToRedo = redoStack.removeAt(redoStack.lastIndex)
    paths.add(pathToRedo)
    return pathToRedo
}
