package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrawActiveStrokeStateHolderTest {
    @Test
    fun newHolder_hasNoActivePathAndStartsAtTriggerZero() {
        val holder = DrawActiveStrokeStateHolder()
        assertNull(holder.activePath)
        assertEquals(0, holder.redrawTrigger)
    }

    @Test
    fun clearAndInvalidate_bumpRedrawTriggerAndLineToWithoutStrokeIsSafe() {
        val holder = DrawActiveStrokeStateHolder()
        holder.lineTo(12f, 34f)
        assertEquals(1, holder.redrawTrigger)
        assertNull(holder.activePath)

        holder.invalidate()
        assertEquals(2, holder.redrawTrigger)

        holder.clear()
        assertEquals(3, holder.redrawTrigger)
        assertNull(holder.activePath)

        // Clearing again still invalidates the canvas, matching pathUpdateTrigger++ on pen-up.
        holder.clear()
        assertEquals(4, holder.redrawTrigger)
    }
}
