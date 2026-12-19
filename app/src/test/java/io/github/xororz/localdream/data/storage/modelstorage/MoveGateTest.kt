package io.github.xororz.localdream.data.storage.modelstorage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveGateTest {
    @Test
    fun unlessMovingRunsBlockWhenIdle() {
        val gate = MoveGate()
        assertEquals("ok", gate.unlessMoving { "ok" })
        assertNull(gate.unlessMoving<String?> { null })
    }

    @Test
    fun enteredMoveBlocksUnlessMovingUntilExited() {
        val gate = MoveGate()
        var entered = 0
        assertTrue(
            gate.tryEnterMove(isBusy = { false }) {
                entered++
            },
        )
        assertEquals(1, entered)
        assertNull(gate.unlessMoving { "blocked" })
        var exited = 0
        gate.exitMove { exited++ }
        assertEquals(1, exited)
        assertEquals("open", gate.unlessMoving { "open" })
    }

    @Test
    fun busyPredicateRejectsEntryWithoutRunningCallback() {
        val gate = MoveGate()
        var entered = false
        assertFalse(
            gate.tryEnterMove(isBusy = { true }) {
                entered = true
            },
        )
        assertFalse(entered)
        assertTrue(gate.unlessMoving { "still-open" } != null)
        assertTrue(gate.tryEnterMove(isBusy = { false }) {})
    }

    @Test
    fun gateStateIsVisibleToCallbacksWhileHoldingTheLock() {
        val gate = MoveGate()
        assertTrue(
            gate.tryEnterMove(isBusy = { false }) {
                assertNull(gate.unlessMoving { "visible-during-enter" })
            },
        )
        var seenDuringExit: String? = null
        gate.exitMove { seenDuringExit = gate.unlessMoving { "visible-during-exit" } }
        assertEquals("visible-during-exit", seenDuringExit)
    }

    @Test
    fun busyPredicateIsSkippedWhileMoveAlreadyEntered() {
        val gate = MoveGate()
        var busyChecks = 0
        assertTrue(
            gate.tryEnterMove(isBusy = {
                busyChecks++
                false
            }) {},
        )
        assertFalse(
            gate.tryEnterMove(isBusy = {
                busyChecks++
                false
            }) {},
        )
        assertEquals(1, busyChecks)
    }
}
