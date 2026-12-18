package io.github.xororz.localdream.ui.screens.models

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.Model

/**
 * Selection, pinning and rename/delete dialog state for the model list. Pure
 * state transitions only: persistence (PinnedModels, ModelRepository, file
 * deletion) stays in the screen's coroutine handlers.
 */
class ModelSelectionStateHolder(initialPinnedIds: List<String> = emptyList()) {
    var isSelectionMode by mutableStateOf(false)
        private set
    var selectedModels by mutableStateOf<Set<Model>>(emptySet())
        private set

    // Ordered pinned ids; drives the pinned-first sort within each tab.
    var pinnedIds by mutableStateOf(initialPinnedIds)
        private set

    var renameTarget by mutableStateOf<Model?>(null)
        private set
    var showDeleteConfirm by mutableStateOf(false)
        private set

    val selectedCount: Int
        get() = selectedModels.size

    val allSelectedPinned: Boolean
        get() = selectedModels.isNotEmpty() && selectedModels.all { it.id in pinnedIds }

    /** Only a single selected custom model can be renamed. */
    val renameCandidate: Model?
        get() = if (!isSelectionMode) {
            null
        } else {
            selectedModels.singleOrNull()?.takeIf { it.isCustom }
        }

    fun enterSelection(model: Model) {
        if (isSelectionMode || !model.isDownloaded) return
        isSelectionMode = true
        selectedModels = setOf(model)
    }

    fun toggleSelection(model: Model) {
        if (!isSelectionMode || !model.isDownloaded) return
        selectedModels = if (model in selectedModels) {
            selectedModels - model
        } else {
            selectedModels + model
        }
        if (selectedModels.isEmpty()) {
            isSelectionMode = false
        }
    }

    fun exitSelection() {
        isSelectionMode = false
        selectedModels = emptySet()
    }

    fun updatePinnedIds(ids: List<String>) {
        pinnedIds = ids
    }

    fun finishPinToggle(ids: List<String>) {
        pinnedIds = ids
        exitSelection()
    }

    fun requestRename(model: Model) {
        renameTarget = model
    }

    fun dismissRename() {
        renameTarget = null
    }

    /**
     * Closes the rename dialog and leaves selection mode before the rename
     * coroutine starts; returns the model being renamed.
     */
    fun consumeRename(): Model? {
        val target = renameTarget ?: return null
        renameTarget = null
        isSelectionMode = false
        selectedModels = emptySet()
        return target
    }

    fun requestDelete() {
        if (selectedModels.isNotEmpty()) {
            showDeleteConfirm = true
        }
    }

    fun dismissDelete() {
        showDeleteConfirm = false
    }

    /**
     * Closes the confirmation dialog and exits selection mode while keeping a
     * snapshot for the delete coroutine. Call [finishDelete] when it ends.
     */
    fun beginDelete(): List<Model> {
        if (selectedModels.isEmpty()) {
            showDeleteConfirm = false
            return emptyList()
        }
        showDeleteConfirm = false
        isSelectionMode = false
        return selectedModels.toList()
    }

    fun finishDelete() {
        selectedModels = emptySet()
    }
}
