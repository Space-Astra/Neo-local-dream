package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawHistoryStateHolderTest {
    @Test
    fun newHolder_startsEmptyWithoutUndoRedoOrVersion() {
        val holder = DrawHistoryStateHolder<String>()
        assertTrue(holder.strokes.isEmpty())
        assertEquals(0, holder.strokeCount)
        assertFalse(holder.canUndo)
        assertFalse(holder.canRedo)
        assertEquals(0, holder.committedVersion)
        assertTrue(holder.snapshot().isEmpty())
    }

    @Test
    fun record_appendsStrokeClearsRedoAndBumpsVersion() {
        val holder = DrawHistoryStateHolder<String>()
        holder.record("a")
        assertEquals(listOf("a"), holder.strokes)
        assertEquals(1, holder.strokeCount)
        assertTrue(holder.canUndo)
        assertFalse(holder.canRedo)
        assertEquals(1, holder.committedVersion)

        holder.record("b")
        assertEquals(listOf("a", "b"), holder.strokes)
        assertEquals(2, holder.strokeCount)
        assertEquals(2, holder.committedVersion)

        // snapshots are immutable lists: later records do not mutate an earlier snapshot.
        val snapshot = holder.snapshot()
        holder.record("c")
        assertEquals(listOf("a", "b"), snapshot)
        assertEquals(listOf("a", "b", "c"), holder.strokes)
    }

    @Test
    fun undoAndRedo_restoreStrokesInLifoOrderAndBumpVersion() {
        val holder = DrawHistoryStateHolder<Int>()
        holder.record(1)
        holder.record(2)
        holder.record(3)
        assertEquals(3, holder.committedVersion)

        assertTrue(holder.undo())
        assertEquals(listOf(1, 2), holder.strokes)
        assertTrue(holder.canUndo)
        assertTrue(holder.canRedo)
        assertEquals(4, holder.committedVersion)

        assertTrue(holder.undo())
        assertEquals(listOf(1), holder.strokes)
        assertEquals(5, holder.committedVersion)

        assertTrue(holder.redo())
        assertEquals(listOf(1, 2), holder.strokes)
        assertTrue(holder.canRedo)
        assertEquals(6, holder.committedVersion)

        assertTrue(holder.redo())
        assertEquals(listOf(1, 2, 3), holder.strokes)
        assertFalse(holder.canRedo)
        assertEquals(7, holder.committedVersion)
    }

    @Test
    fun undoAndRedo_onEmptyStacksReturnFalseWithoutChangingVersion() {
        val holder = DrawHistoryStateHolder<String>()
        assertFalse(holder.undo())
        assertFalse(holder.redo())
        assertEquals(0, holder.committedVersion)

        holder.record("only")
        assertEquals(1, holder.committedVersion)
        assertTrue(holder.undo())
        assertEquals(2, holder.committedVersion)
        assertFalse(holder.undo())
        assertEquals(2, holder.committedVersion)

        assertTrue(holder.redo())
        assertEquals(3, holder.committedVersion)
        assertFalse(holder.redo())
        assertEquals(3, holder.committedVersion)
    }

    @Test
    fun recordAfterUndo_dropsRedoHistory() {
        val holder = DrawHistoryStateHolder<String>()
        holder.record("a")
        holder.record("b")
        assertTrue(holder.undo())
        assertTrue(holder.canRedo)

        holder.record("c")
        assertEquals(listOf("a", "c"), holder.strokes)
        assertFalse(holder.canRedo)
        assertFalse(holder.redo())
        assertEquals(listOf("a", "c"), holder.strokes)
        assertEquals(4, holder.committedVersion)
    }

    @Test
    fun clear_emptiesBothStacksAndBlocksUndoRedo() {
        val holder = DrawHistoryStateHolder<String>()
        holder.record("a")
        holder.record("b")
        assertTrue(holder.undo())
        assertTrue(holder.canRedo)

        holder.clear()
        assertTrue(holder.strokes.isEmpty())
        assertEquals(0, holder.strokeCount)
        assertFalse(holder.canUndo)
        assertFalse(holder.canRedo)
        assertFalse(holder.undo())
        assertFalse(holder.redo())
        assertTrue(holder.snapshot().isEmpty())

        // The holder can still record fresh strokes after clearing.
        holder.record("fresh")
        assertEquals(listOf("fresh"), holder.strokes)
        assertTrue(holder.canUndo)
        assertFalse(holder.canRedo)
    }
}
