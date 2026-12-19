package io.github.xororz.localdream.data.storage.modelstorage

import io.github.xororz.localdream.data.ModelStorage.Location
import java.util.Locale

internal data class MoveNameConflicts(
    val clashes: List<String>,
    val taken: List<String>,
)

/**
 * Pure rename and conflict rules for moving top-level entries between storage
 * roots. Download/ ignores letter case; app storage does not.
 */
internal object ModelMoveNameRules {
    fun clashes(
        to: Location,
        subdir: String,
        names: List<String>,
        destinationNames: List<String>,
        isReserved: (String, Boolean) -> Boolean,
    ): List<String> {
        if (to != Location.DOWNLOADS) return emptyList()
        val clashes = mutableListOf<String>()
        // Download/ ignores letter case: these would land in one folder.
        names.groupBy { it.lowercase(Locale.ROOT) }.values
            .filter { it.size > 1 }
            .forEach { clashes += it.joinToString(" / ") }
        for (name in names) {
            val twin = destinationNames.firstOrNull { it != name && it.equals(name, ignoreCase = true) }
            if (twin != null) {
                clashes += "$name / $twin"
            } else if (subdir == ModelStorageLayout.MODELS_DIR &&
                isReserved(name, true) &&
                !isReserved(name, false)
            ) {
                // A custom model named like a built-in one in another case.
                clashes += name
            }
        }
        return clashes
    }

    fun taken(
        names: List<String>,
        resuming: Boolean,
        existsAtDestination: (String) -> Boolean,
    ): List<String> = if (resuming) emptyList() else names.filter(existsAtDestination)
}
