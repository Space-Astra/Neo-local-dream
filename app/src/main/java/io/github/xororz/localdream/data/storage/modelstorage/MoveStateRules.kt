package io.github.xororz.localdream.data.storage.modelstorage

import io.github.xororz.localdream.data.ModelStorage.MoveState

/**
 * Immutable byte-progress accumulation for a storage move.
 */
internal data class MoveProgress(
    val doneBytes: Long,
    val totalBytes: Long,
) {
    fun advance(deltaBytes: Long): MoveProgress = copy(doneBytes = doneBytes + deltaBytes)

    fun toMoveState(): MoveState = MoveState.Moving(doneBytes, totalBytes)
}

/**
 * Pure reductions for the published [MoveState].
 */
internal object MoveStateRules {
    fun started(): MoveState = MoveState.Moving(0, 0)

    fun completed(): MoveState = MoveState.Done

    fun failed(error: Exception): MoveState = MoveState.Failed(error.message ?: error.javaClass.simpleName)

    /** The state to publish on clear, or null while a move is still running. */
    fun cleared(current: MoveState): MoveState? = if (current is MoveState.Moving) null else MoveState.Idle
}
