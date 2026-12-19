package io.github.xororz.localdream.data.storage.modelstorage

import io.github.xororz.localdream.data.ModelStorage.MoveState
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoveStateRulesTest {
    @Test
    fun startedStateIsZeroedMovingProgress() {
        assertEquals(MoveState.Moving(0, 0), MoveStateRules.started())
    }

    @Test
    fun terminalStatesReduceToDoneAndFailureMessage() {
        assertEquals(MoveState.Done, MoveStateRules.completed())
        assertEquals(MoveState.Failed("disk full"), MoveStateRules.failed(IOException("disk full")))
        assertEquals(MoveState.Failed("IllegalStateException"), MoveStateRules.failed(IllegalStateException()))
        assertEquals(MoveState.Failed("IOException"), MoveStateRules.failed(IOException()))
    }

    @Test
    fun clearResetsTerminalStatesAndLeavesMovingAlone() {
        assertNull(MoveStateRules.cleared(MoveState.Moving(1, 2)))
        assertEquals(MoveState.Idle, MoveStateRules.cleared(MoveState.Done))
        assertEquals(MoveState.Idle, MoveStateRules.cleared(MoveState.Failed("failed")))
        assertEquals(MoveState.Idle, MoveStateRules.cleared(MoveState.Idle))
    }

    @Test
    fun progressAdvancesImmutablyAndPublishesSnapshots() {
        val initial = MoveProgress(doneBytes = 0, totalBytes = 100)
        val first = initial.advance(30)
        val second = first.advance(70)

        assertEquals(MoveProgress(0, 100), initial)
        assertEquals(MoveProgress(30, 100), first)
        assertEquals(MoveProgress(100, 100), second)
        assertEquals(MoveState.Moving(30, 100), first.toMoveState())
        assertEquals(MoveState.Moving(100, 100), second.toMoveState())
    }
}
