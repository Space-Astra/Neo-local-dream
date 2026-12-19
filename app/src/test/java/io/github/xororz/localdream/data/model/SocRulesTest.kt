package io.github.xororz.localdream.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocRulesTest {
    @Test
    fun chipsetSuffixMapsKnownSocsAndFallsBackToMinForOtherSmParts() {
        assertEquals("8gen1", SocRules.chipsetSuffix("SM8475"))
        assertEquals("8gen1", SocRules.chipsetSuffix("SM8450"))
        assertEquals("8gen2", SocRules.chipsetSuffix("SM8550"))
        assertEquals("8gen2", SocRules.chipsetSuffix("SM8550P"))
        assertEquals("8gen2", SocRules.chipsetSuffix("QCS8550"))
        assertEquals("8gen2", SocRules.chipsetSuffix("QCM8550"))
        assertEquals("8gen2", SocRules.chipsetSuffix("SM8650"))
        assertEquals("8gen2", SocRules.chipsetSuffix("SM8750"))
        assertEquals("8gen2", SocRules.chipsetSuffix("SM8850"))
        assertEquals("8gen2", SocRules.chipsetSuffix("SM8975"))
        assertEquals("min", SocRules.chipsetSuffix("SM9999"))
        assertEquals(16, SocRules.chipsetModelSuffixes.size)
    }

    @Test
    fun chipsetSuffixSkipsUnknownAndCaseMismatchedParts() {
        assertNull(SocRules.chipsetSuffix("CPU"))
        assertNull(SocRules.chipsetSuffix(""))
        assertNull(SocRules.chipsetSuffix("MT6989"))
        assertNull(SocRules.chipsetSuffix("sm8550"))
    }

    @Test
    fun isQualcommSocAcceptsAllQualcommPrefixesIgnoringCase() {
        val prefixes = listOf(
            "SM", "QCS", "QCM", "CQ", "IPQ", "SXR", "AIC", "SSG",
            "SC", "SA", "SDM", "MSM", "QRB", "X1E", "X1P",
        )
        prefixes.forEach { prefix ->
            assertTrue(prefix, SocRules.isQualcommSoc("${prefix}123"))
            assertTrue(prefix, SocRules.isQualcommSoc("${prefix.lowercase()}123"))
        }
        assertFalse(SocRules.isQualcommSoc("CPU"))
        assertFalse(SocRules.isQualcommSoc(""))
        assertFalse(SocRules.isQualcommSoc("MT6989"))
    }

    @Test
    fun isSdxlCapableSocMatchesTheExplicitAllowList() {
        val capable = listOf(
            "SM8750",
            "SM8750P",
            "SM8850",
            "SM8850P",
            "SM8845",
            "SM8950",
            "SM8975",
            "SM8650",
        )
        capable.forEach { soc -> assertTrue(soc, SocRules.isSdxlCapableSoc(soc)) }

        listOf("SM8650P", "SM8550", "SM8475", "CPU", "", "sm8750").forEach { soc ->
            assertFalse(soc, SocRules.isSdxlCapableSoc(soc))
        }
    }
}
