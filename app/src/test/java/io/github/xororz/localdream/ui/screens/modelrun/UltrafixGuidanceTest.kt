package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UltrafixGuidanceTest {
    @Test
    fun evaluate_readinessAllClear() {
        val readiness = evaluateUltrafixReadiness(isSdxl = true, useImg2img = true, cfg = 1f)
        assertTrue(readiness.canRunInline)
        assertFalse(readiness.canApplyRecommended)
        assertTrue(readiness.blockers.isEmpty())
    }

    @Test
    fun evaluate_cfgOnlyBlockerIsFixableInPlace() {
        val readiness = evaluateUltrafixReadiness(isSdxl = true, useImg2img = true, cfg = 7f)
        assertEquals(listOf(UltrafixBlocker.CFG_NOT_ONE), readiness.blockers)
        assertFalse(readiness.canRunInline)
        assertTrue(readiness.canApplyRecommended)
    }

    @Test
    fun evaluate_nonSdxlIsNotFixableByApplyingCfg() {
        val readiness = evaluateUltrafixReadiness(isSdxl = false, useImg2img = true, cfg = 1f)
        assertEquals(listOf(UltrafixBlocker.NOT_SDXL), readiness.blockers)
        assertFalse(readiness.canApplyRecommended)
        val withCfg = evaluateUltrafixReadiness(isSdxl = false, useImg2img = true, cfg = 7f)
        assertEquals(listOf(UltrafixBlocker.NOT_SDXL, UltrafixBlocker.CFG_NOT_ONE), withCfg.blockers)
        assertFalse(withCfg.canApplyRecommended)
    }

    @Test
    fun evaluate_missingVaeEncoderBlocksEvenForSdxlCfgOne() {
        val readiness = evaluateUltrafixReadiness(isSdxl = true, useImg2img = false, cfg = 1f)
        assertEquals(listOf(UltrafixBlocker.IMG2IMG_DISABLED), readiness.blockers)
        assertFalse(readiness.canApplyRecommended)
        val allBad = evaluateUltrafixReadiness(isSdxl = false, useImg2img = false, cfg = 2f)
        assertEquals(
            listOf(
                UltrafixBlocker.NOT_SDXL,
                UltrafixBlocker.IMG2IMG_DISABLED,
                UltrafixBlocker.CFG_NOT_ONE,
            ),
            allBad.blockers,
        )
        assertFalse(allBad.canApplyRecommended)
    }
}
