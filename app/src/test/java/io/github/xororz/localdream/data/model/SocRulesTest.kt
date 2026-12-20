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
    fun chipsetSuffixNormalizesCaseAndRejectsOtherVendors() {
        assertEquals("8gen2", SocRules.chipsetSuffix("sm8550"))
        assertEquals("8gen2", SocRules.chipsetSuffix("  sm8850-ac  "))
        assertNull(SocRules.chipsetSuffix("CPU"))
        assertNull(SocRules.chipsetSuffix(""))
        assertNull(SocRules.chipsetSuffix("MT6989"))
        assertNull(SocRules.chipsetSuffix("qcom"))
    }

    @Test
    fun chipsetSuffixMapsRedmiK100ProMaxSkuSuffixesToFlagshipTier() {
        listOf(
            "SM8850-AC",
            "SM8850-1-AB",
            "SM8850-1-AD",
            "SM8850-5-AC",
            "SM8850P-AD",
            "sm8850-ac",
            " SM8850-AC ",
        ).forEach { soc -> assertEquals(soc, "8gen2", SocRules.chipsetSuffix(soc)) }
        listOf("SM8750-AB", "SM8650-AB", "SM8550-AC", "SM8475-AB").forEach { soc ->
            assertTrue(soc, SocRules.chipsetSuffix(soc) != null)
        }
        assertEquals("8gen1", SocRules.chipsetSuffix("SM8475-AB"))
    }

    @Test
    fun canonicalSocModelResolvesSkuCodenamesAndGarbledIds() {
        assertEquals("SM8850", SocRules.canonicalSocModel("SM8850-AC"))
        assertEquals("SM8850P", SocRules.canonicalSocModel("SM8850P-AD"))
        assertEquals("SM8850", SocRules.canonicalSocModel("canoe"))
        assertEquals("SM8850", SocRules.canonicalSocModel("KAANAPALI"))
        assertEquals("SM8750", SocRules.canonicalSocModel("sun"))
        assertEquals("SM8650", SocRules.canonicalSocModel("pineapple"))
        assertEquals("SM8750", SocRules.canonicalSocModel("CQ8750S"))
        assertEquals("SM8850", SocRules.canonicalSocModel("CQ8850S"))
        assertEquals("SM9999-AC", SocRules.canonicalSocModel("SM9999-AC"))
        assertNull(SocRules.canonicalSocModel("qcom"))
        assertNull(SocRules.canonicalSocModel("MT6989"))
        assertNull(SocRules.canonicalSocModel(""))
    }

    @Test
    fun ditCapabilityAndConvRotSelectionUnderstandSkuSuffixes() {
        assertEquals(8850, SocRules.socPartNumber("SM8850-AC"))
        assertEquals(8850, SocRules.socPartNumber("SM8850-1-AB"))
        assertEquals(8750, SocRules.socPartNumber("SM8750P"))
        assertEquals(8550, SocRules.socPartNumber("SM8550-AB"))
        assertEquals(8475, SocRules.socPartNumber("SM8475-AB"))
        assertEquals(0, SocRules.socPartNumber("MT6989"))
        assertEquals(0, SocRules.socPartNumber(""))
        assertEquals(9999, SocRules.socPartNumber("SM9999-AC"))

        assertTrue(SocRules.isDitCapableSoc("SM8850-AC"))
        assertTrue(SocRules.isDitCapableSoc("SM8550-AB"))
        assertFalse(SocRules.isDitCapableSoc("SM8475-AB"))
        assertTrue(SocRules.usesConvRotWeights("SM8550-AB"))
        assertTrue(SocRules.usesConvRotWeights("SM8650-AC"))
        assertFalse(SocRules.usesConvRotWeights("SM8750-AB"))
        assertFalse(SocRules.usesConvRotWeights("SM8850-AC"))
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

        listOf("SM8650P", "SM8550", "SM8475", "CPU", "").forEach { soc ->
            assertFalse(soc, SocRules.isSdxlCapableSoc(soc))
        }
        assertTrue(SocRules.isSdxlCapableSoc("sm8750"))
    }

    @Test
    fun isSdxlCapableSocAcceptsRedmiK100ProMaxSkuVariants() {
        listOf("SM8850-AC", "SM8850-1-AB", "SM8850-5-AC", "SM8850P-AD", "SM8975-AC").forEach { soc ->
            assertTrue(soc, SocRules.isSdxlCapableSoc(soc))
        }
        listOf("SM8550-AC", "SM8475-AB", "MT6989").forEach { soc ->
            assertFalse(soc, SocRules.isSdxlCapableSoc(soc))
        }
    }
}
