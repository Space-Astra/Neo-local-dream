package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.db.GenerationPresetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetPresetsRulesTest {
    private fun preset(
        id: Long = 7L,
        name: String = "Old",
        category: String = "old category",
        prompt: String = "old prompt",
        negativePrompt: String = "old negative",
        steps: Int? = 12,
        cfg: Float? = 5.5f,
        seed: Long? = 42L,
        scheduler: String? = "euler",
        denoiseStrength: Float? = 0.4f,
        favorite: Boolean = false,
        updatedAt: Long = 111L,
    ) = GenerationPresetEntity(
        id = id,
        name = name,
        category = category,
        prompt = prompt,
        negativePrompt = negativePrompt,
        steps = steps,
        cfg = cfg,
        seed = seed,
        scheduler = scheduler,
        denoiseStrength = denoiseStrength,
        favorite = favorite,
        updatedAt = updatedAt,
    )

    @Test
    fun presetImportName_usesNextOneBasedSlot() {
        assertEquals("Preset 1", presetImportName(0))
        assertEquals("Preset 4", presetImportName(3))
    }

    @Test
    fun presetMetaSummary_formatsAllFieldsInOrder() {
        assertEquals(
            "Steps 20 · CFG 7.5 · Euler",
            presetMetaSummary(steps = 20, cfg = 7.5f, scheduler = "Euler"),
        )
    }

    @Test
    fun presetMetaSummary_skipsMissingAndBlankFields() {
        assertNull(presetMetaSummary(steps = null, cfg = null, scheduler = null))
        assertNull(presetMetaSummary(steps = null, cfg = null, scheduler = "   "))
        assertEquals("Steps 28", presetMetaSummary(steps = 28, cfg = null, scheduler = ""))
        assertEquals("CFG 6.5", presetMetaSummary(steps = null, cfg = 6.5f, scheduler = "  "))
        assertEquals("DPM++ 2M", presetMetaSummary(steps = null, cfg = null, scheduler = "DPM++ 2M"))
    }

    @Test
    fun presetMetaSummary_preservesSchedulerTextVerbatim() {
        assertEquals(" euler ", presetMetaSummary(steps = null, cfg = null, scheduler = " euler "))
    }

    @Test
    fun editorDraft_fromNullStartsEmptyAndCannotSave() {
        val draft = AssetPresetEditorDraft.from(null)
        assertEquals("", draft.name)
        assertEquals("", draft.category)
        assertEquals("", draft.prompt)
        assertEquals("", draft.negativePrompt)
        assertEquals("", draft.stepsText)
        assertEquals("", draft.cfgText)
        assertEquals("", draft.scheduler)
        assertFalse(draft.canSave)
    }

    @Test
    fun editorDraft_canSaveRequiresNonBlankName() {
        assertFalse(AssetPresetEditorDraft(name = "   ").canSave)
        assertFalse(AssetPresetEditorDraft(name = "").canSave)
        assertTrue(AssetPresetEditorDraft(name = " Portrait ").canSave)
    }

    @Test
    fun editorDraft_fromEntitySeedsEveryField() {
        val initial = preset(
            name = "Portrait",
            category = "Style",
            prompt = "detailed portrait",
            negativePrompt = "blurry",
            steps = 24,
            cfg = 7.5f,
            scheduler = "dpmpp",
        )

        assertEquals(
            AssetPresetEditorDraft(
                name = "Portrait",
                category = "Style",
                prompt = "detailed portrait",
                negativePrompt = "blurry",
                stepsText = "24",
                cfgText = "7.5",
                scheduler = "dpmpp",
            ),
            AssetPresetEditorDraft.from(initial),
        )
    }

    @Test
    fun editorDraft_fromEntityLeavesMissingOptionalsEmpty() {
        val draft = AssetPresetEditorDraft.from(
            preset(steps = null, cfg = null, scheduler = null),
        )
        assertEquals("", draft.stepsText)
        assertEquals("", draft.cfgText)
        assertEquals("", draft.scheduler)
    }

    @Test
    fun editorDraft_toEntityFromNullTrimsSelectedFieldsAndParsesValues() {
        val draft = AssetPresetEditorDraft(
            name = "  Portrait  ",
            category = "  style  ",
            prompt = "  keep prompt whitespace  ",
            negativePrompt = "  keep negative whitespace  ",
            stepsText = " 28 ",
            cfgText = " 6.5 ",
            scheduler = "  dpmpp  ",
        )

        val entity = draft.toEntity(null)
        assertEquals(0L, entity.id)
        assertEquals("Portrait", entity.name)
        assertEquals("style", entity.category)
        assertEquals("  keep prompt whitespace  ", entity.prompt)
        assertEquals("  keep negative whitespace  ", entity.negativePrompt)
        assertEquals(28, entity.steps)
        assertEquals(6.5f, entity.cfg)
        assertEquals("dpmpp", entity.scheduler)
        assertNull(entity.seed)
        assertNull(entity.denoiseStrength)
        assertFalse(entity.favorite)
    }

    @Test
    fun editorDraft_toEntityDropsInvalidNumbersAndBlankScheduler() {
        val draft = AssetPresetEditorDraft(
            name = "Test",
            stepsText = "3.5",
            cfgText = "not-a-number",
            scheduler = "   ",
        )

        val entity = draft.toEntity(null)
        assertNull(entity.steps)
        assertNull(entity.cfg)
        assertNull(entity.scheduler)
    }

    @Test
    fun editorDraft_toEntityFromExistingPreservesHiddenFields() {
        val initial = preset(
            id = 99L,
            seed = 123456789L,
            denoiseStrength = 0.6f,
            favorite = true,
            updatedAt = 555L,
        )
        val draft = AssetPresetEditorDraft(
            name = " New Name ",
            category = " New Category ",
            prompt = "new prompt",
            negativePrompt = "new negative",
            stepsText = "30",
            cfgText = "8.25",
            scheduler = " dpmpp ",
        )

        val saved = draft.toEntity(initial)
        assertEquals(99L, saved.id)
        assertEquals(123456789L, saved.seed ?: 0L)
        assertEquals(0.6f, saved.denoiseStrength ?: 0f)
        assertTrue(saved.favorite)
        assertEquals(555L, saved.updatedAt)
        assertEquals("New Name", saved.name)
        assertEquals("New Category", saved.category)
        assertEquals("new prompt", saved.prompt)
        assertEquals("new negative", saved.negativePrompt)
        assertEquals(30, saved.steps)
        assertEquals(8.25f, saved.cfg)
        assertEquals("dpmpp", saved.scheduler)
    }

    @Test
    fun editorDraft_toEntityClearsOptionalFieldsWhenEmpty() {
        val initial = preset(steps = 12, cfg = 5.5f, scheduler = "euler")

        val saved = AssetPresetEditorDraft(name = "Cleared").toEntity(initial)
        assertNull(saved.steps)
        assertNull(saved.cfg)
        assertNull(saved.scheduler)
    }
}
