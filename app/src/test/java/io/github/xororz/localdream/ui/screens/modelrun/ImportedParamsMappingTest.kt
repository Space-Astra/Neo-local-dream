package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShareField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImportedParamsMappingTest {
    private val imported = ImportedParams(
        prompt = "a fox",
        negativePrompt = "lowres",
        steps = 12,
        cfg = 3.5f,
        seed = 98765L,
        scheduler = "euler_a",
        denoiseStrength = 0.45f,
        mode = GenerationMode.IMG2IMG,
    )

    @Test
    fun allSelectedFieldsMapToUpdate() {
        val update = buildImportedParamsUpdate(imported, ParamShareField.entries.toSet())
        assertEquals("a fox", update.prompt)
        assertEquals("lowres", update.negativePrompt)
        assertEquals(12f, update.steps)
        assertEquals(3.5f, update.cfg)
        assertEquals("98765", update.seed)
        assertEquals("euler_a", update.scheduler)
        assertEquals(0.45f, update.denoiseStrength)
    }

    @Test
    fun onlySelectedFieldsAreProduced() {
        val update = buildImportedParamsUpdate(
            imported,
            setOf(ParamShareField.CFG, ParamShareField.SCHEDULER),
        )
        assertNull(update.prompt)
        assertNull(update.negativePrompt)
        assertNull(update.steps)
        assertEquals(3.5f, update.cfg)
        assertNull(update.seed)
        assertEquals("euler_a", update.scheduler)
        assertNull(update.denoiseStrength)
    }

    @Test
    fun emptySelectionProducesNoChanges() {
        assertEquals(ImportedParamsUpdate(), buildImportedParamsUpdate(imported, emptySet()))
    }

    @Test
    fun missingValuesStayNullExceptSeedWhichClearsToRandom() {
        val sparse = ImportedParams(seed = null, prompt = null)
        val update = buildImportedParamsUpdate(sparse, ParamShareField.entries.toSet())
        assertNull(update.prompt)
        assertNull(update.negativePrompt)
        assertNull(update.steps)
        assertNull(update.cfg)
        assertEquals("", update.seed)
        assertNull(update.scheduler)
        assertNull(update.denoiseStrength)
    }

    @Test
    fun modeFieldIsNotPartOfTheUpdate() {
        // MODE is intentionally not applicable via clipboard import; selecting
        // only MODE yields no live-control changes.
        val update = buildImportedParamsUpdate(imported, setOf(ParamShareField.MODE))
        assertEquals(ImportedParamsUpdate(), update)
    }
}
