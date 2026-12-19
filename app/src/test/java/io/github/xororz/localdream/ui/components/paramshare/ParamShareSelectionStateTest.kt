package io.github.xororz.localdream.ui.components.paramshare

import io.github.xororz.localdream.utils.ParamShareField
import io.github.xororz.localdream.utils.ParamShareField.CFG
import io.github.xororz.localdream.utils.ParamShareField.DENOISE_STRENGTH
import io.github.xororz.localdream.utils.ParamShareField.NEGATIVE_PROMPT
import io.github.xororz.localdream.utils.ParamShareField.PROMPT
import io.github.xororz.localdream.utils.ParamShareField.SCHEDULER
import io.github.xororz.localdream.utils.ParamShareField.SEED
import io.github.xororz.localdream.utils.ParamShareField.STEPS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParamShareSelectionStateTest {
    private val all = listOf(
        PROMPT,
        NEGATIVE_PROMPT,
        STEPS,
        CFG,
        SEED,
        SCHEDULER,
        DENOISE_STRENGTH,
    )

    @Test
    fun initialFieldSelection_selectsEveryOfferedField() {
        assertEquals(all.toSet(), initialFieldSelection(all))
        assertEquals(emptySet<ParamShareField>(), initialFieldSelection(emptyList()))
        assertEquals(setOf(PROMPT, STEPS), initialFieldSelection(listOf(PROMPT, STEPS, PROMPT)))
    }

    @Test
    fun toggleFieldSelection_addsRemovesAndKeepsOriginalUntouched() {
        val original = setOf(PROMPT, STEPS)
        assertEquals(setOf(PROMPT, STEPS, CFG), toggleFieldSelection(original, CFG))
        assertEquals(setOf(STEPS), toggleFieldSelection(original, PROMPT))
        assertEquals(setOf(PROMPT, STEPS), original)
        assertEquals(
            setOf(PROMPT, STEPS),
            toggleFieldSelection(toggleFieldSelection(original, CFG), CFG),
        )
    }

    @Test
    fun areAllFieldsSelected_usesSameSizeComparisonAsDialogs() {
        assertTrue(areAllFieldsSelected(emptySet(), emptyList()))
        assertTrue(areAllFieldsSelected(all.toSet(), all))
        assertFalse(areAllFieldsSelected(all.toSet() - STEPS, all))
        assertFalse(areAllFieldsSelected(setOf(PROMPT), all))
        // The legacy confirm row only compared cardinalities.
        assertTrue(areAllFieldsSelected(setOf(PROMPT), listOf(STEPS)))
        assertFalse(areAllFieldsSelected(setOf(PROMPT, STEPS), all))
    }

    @Test
    fun toggleAllFieldSelection_clearsWhenAllSelectedElseSelectsAll() {
        assertEquals(emptySet<ParamShareField>(), toggleAllFieldSelection(all.toSet(), all))
        assertEquals(all.toSet(), toggleAllFieldSelection(setOf(PROMPT), all))
        assertEquals(all.toSet(), toggleAllFieldSelection(emptySet(), all))
        assertEquals(emptySet<ParamShareField>(), toggleAllFieldSelection(emptySet(), emptyList()))
    }

    @Test
    fun fieldSelectionState_togglesAndTogglesAll() {
        var state = FieldSelectionState.allSelected(all)
        assertTrue(state.canConfirm)
        assertEquals(all.toSet(), state.selected)

        state = state.toggle(STEPS)
        assertFalse(STEPS in state.selected)
        assertTrue(PROMPT in state.selected)
        assertEquals(all.size - 1, state.selected.size)
        assertTrue(state.canConfirm)

        state = state.toggleAll(all)
        assertEquals(all.toSet(), state.selected)

        state = state.toggleAll(all)
        assertEquals(emptySet<ParamShareField>(), state.selected)
        assertFalse(state.canConfirm)

        state = state.toggle(CFG)
        assertEquals(setOf(CFG), state.selected)
        assertTrue(state.canConfirm)

        state = state.toggle(CFG)
        assertEquals(emptySet<ParamShareField>(), state.selected)
        assertFalse(state.canConfirm)
    }

    @Test
    fun fieldSelectionState_allSelectedWithNoAvailableFieldsCannotConfirm() {
        val state = FieldSelectionState.allSelected(emptyList())
        assertEquals(emptySet<ParamShareField>(), state.selected)
        assertFalse(state.canConfirm)
        assertTrue(areAllFieldsSelected(state.selected, emptyList()))
        assertEquals(emptySet<ParamShareField>(), state.toggleAll(emptyList()).selected)
    }

    @Test
    fun fieldSelectionState_toggleAllUsesProvidedAvailableFields() {
        val state = FieldSelectionState(selected = setOf(CFG))
        val updated = state.toggleAll(listOf(PROMPT, STEPS))
        assertEquals(setOf(PROMPT, STEPS), updated.selected)
        val cleared = updated.toggleAll(listOf(PROMPT, STEPS))
        assertEquals(emptySet<ParamShareField>(), cleared.selected)
    }
}
