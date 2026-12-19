package io.github.xororz.localdream.data.model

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

    fun chipsetSuffix(soc: String): String? {
        if (soc in chipsetModelSuffixes) {
            return chipsetModelSuffixes[soc]
        }
        if (soc.startsWith("SM")) {
            return "min"
        }
        return null
    }

    fun isQualcommSoc(soc: String): Boolean {
        val upper = soc.uppercase()
        return qualcommPrefixes.any { upper.startsWith(it) }
    }

    fun isSdxlCapableSoc(soc: String): Boolean = soc in sdxlCapableSocs
}
