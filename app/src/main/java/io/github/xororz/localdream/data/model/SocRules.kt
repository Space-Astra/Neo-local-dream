package io.github.xororz.localdream.data.model

import java.util.Locale

object SocRules {
    val chipsetModelSuffixes = mapOf(
        "SM8475" to "8gen1",
        "SM8450" to "8gen1",
        "SM8550" to "8gen2",
        "SM8550P" to "8gen2",
        "QCS8550" to "8gen2",
        "QCM8550" to "8gen2",
        "SM8650" to "8gen2",
        "SM8650P" to "8gen2",
        "SM8750" to "8gen2",
        "SM8750P" to "8gen2",
        "SM8850" to "8gen2",
        "SM8850P" to "8gen2",
        "SM8735" to "8gen2",
        "SM8845" to "8gen2",
        "SM8950" to "8gen2",
        "SM8975" to "8gen2",
    )

    private val qualcommPrefixes = listOf(
        "SM", "QCS", "QCM", "CQ", "IPQ", "SXR", "AIC", "SSG",
        "SC", "SA", "SDM", "MSM", "QRB", "X1E", "X1P",
    )

    private val sdxlCapableSocs = setOf(
        "SM8750",
        "SM8750P",
        "SM8850",
        "SM8850P",
        "SM8845",
        "SM8950",
        "SM8975",
        "SM8650",
    )

    // Platform codenames some OEM builds put in ro.board.platform / hardware
    // instead of exposing a usable ro.soc.model.
    private val platformCodenames = mapOf(
        "CANOE" to "SM8850",
        "KAANAPALI" to "SM8850",
        "SUN" to "SM8750",
        "PINEAPPLE" to "SM8650",
        "KALAMA" to "SM8550",
        "TARO" to "SM8450",
        "CAPE" to "SM8475",
    )

    private val garbledQualcommSoc = Regex("^CQ(\\d{4})[A-Z]?$")

    private const val FIRST_DIT_PART_NUMBER = 8550
    private const val FIRST_V79_PART_NUMBER = 8750

    /**
     * Resolves the base Qualcomm part number from the many strings OEMs report
     * as the SoC: plain `SM8850`, SKU-suffixed `SM8850-AC` / `SM8850-1-AB`
     * (Redmi K100 Pro Max reports the standard Snapdragon 8 Elite Gen 5 as
     * `SM8850-AC`), lowercase variants, platform codenames, and garbled
     * `CQxxxx` ids. Returns null when the value does not identify a supported
     * Qualcomm SoC family.
     */
    fun canonicalSocModel(soc: String): String? {
        val normalized = soc.trim().uppercase(Locale.ROOT)
        if (normalized.isEmpty()) return null
        if (normalized in chipsetModelSuffixes) return normalized
        val base = normalized.substringBefore('-')
        if (base in chipsetModelSuffixes) return base
        platformCodenames[normalized]?.let { return it }
        platformCodenames[base]?.let { return it }
        val garbled = garbledQualcommSoc.matchEntire(normalized)
        if (garbled != null) {
            val candidate = "SM${garbled.groupValues[1]}"
            if (candidate in chipsetModelSuffixes) return candidate
        }
        if (normalized.startsWith("SM")) return normalized
        return null
    }

    fun chipsetSuffix(soc: String): String? {
        val canonical = canonicalSocModel(soc) ?: return null
        chipsetModelSuffixes[canonical]?.let { return it }
        if (canonical.startsWith("SM")) return "min"
        return null
    }

    fun isQualcommSoc(soc: String): Boolean {
        val upper = soc.trim().uppercase(Locale.ROOT)
        if (qualcommPrefixes.any { upper.startsWith(it) }) return true
        val canonical = canonicalSocModel(upper) ?: return false
        return qualcommPrefixes.any { canonical.startsWith(it) }
    }

    fun isSdxlCapableSoc(soc: String): Boolean = canonicalSocModel(soc) in sdxlCapableSocs

    fun socPartNumber(soc: String): Int {
        val canonical = canonicalSocModel(soc) ?: return 0
        if (!canonical.startsWith("SM")) return 0
        return canonical.drop(2).takeWhile { it.isDigit() }.toIntOrNull() ?: 0
    }

    fun isDitCapableSoc(soc: String): Boolean = socPartNumber(soc) >= FIRST_DIT_PART_NUMBER

    fun usesConvRotWeights(soc: String): Boolean = socPartNumber(soc) in FIRST_DIT_PART_NUMBER until FIRST_V79_PART_NUMBER
}
