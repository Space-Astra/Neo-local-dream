package io.github.xororz.localdream.data.storage.modelstorage

import android.content.Context
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.ModelStorage.Location
import java.io.File
import java.io.IOException

/**
 * Filesystem-facing preflight name scan. Delegates every naming decision to
 * [ModelMoveNameRules] so the rules stay pure and unit-testable.
 */
internal object ModelMoveNameChecker {
    fun find(
        src: File,
        dst: File,
        to: Location,
        resuming: Boolean,
        isReserved: (String, Boolean) -> Boolean,
    ): MoveNameConflicts {
        val clashes = mutableListOf<String>()
        val taken = mutableListOf<String>()
        for (sub in ModelStorageLayout.movedDirs) {
            val dir = File(src, sub)
            if (!dir.exists()) continue
            val names = dir.list()?.toList() ?: throw IOException("cannot read ${dir.path}")
            val targetDir = File(dst, sub)
            val there = targetDir.list()?.toList().orEmpty()
            clashes += ModelMoveNameRules.clashes(to, sub, names, there, isReserved)
            taken += ModelMoveNameRules.taken(names, resuming) { File(targetDir, it).exists() }
        }
        return MoveNameConflicts(clashes, taken)
    }

    // Turns a move down before anything moves, rather than failing halfway.
    fun check(
        context: Context,
        src: File,
        dst: File,
        to: Location,
        resuming: Boolean,
        isReserved: (String, Boolean) -> Boolean,
    ) {
        val conflicts = find(src, dst, to, resuming, isReserved)
        if (conflicts.clashes.isNotEmpty()) {
            throw IOException(
                context.getString(R.string.model_storage_name_clash, conflicts.clashes.joinToString()),
            )
        }
        if (conflicts.taken.isNotEmpty()) {
            val label = when (to) {
                Location.INTERNAL -> context.getString(R.string.model_storage_internal)
                Location.DOWNLOADS -> context.getString(R.string.model_storage_public, ModelStorage.PUBLIC_FOLDER)
            }
            throw IOException(
                context.getString(R.string.model_storage_conflict, label, conflicts.taken.joinToString()),
            )
        }
    }
}
