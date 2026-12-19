package io.github.xororz.localdream.data.model

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelScanRulesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun classifyRecognizesEachDitMarkerWhenSupported() {
        val markers = mapOf(
            "ZIMAGE" to "zimage",
            "KLEIN" to "klein",
            "QWEN_IMAGE_2_1" to "qwen21",
            "KREA_2_TURBO" to "krea2turbo",
        )
        markers.forEach { (marker, ditKind) ->
            val dir = tmp.newFolder("model_$ditKind")
            File(dir, marker).writeText("")
            assertEquals(
                CustomModelLayout(isNpu = true, ditKind = ditKind),
                ModelScanRules.classifyCustomModel(dir, ditSupported = true),
            )
        }
    }

    @Test
    fun classifyIgnoresDitMarkersWhenUnsupported() {
        val dir = tmp.newFolder("unsupported")
        File(dir, "ZIMAGE").writeText("")
        assertNull(ModelScanRules.classifyCustomModel(dir, ditSupported = false))

        File(dir, "ANIMA").writeText("")
        assertEquals(
            CustomModelLayout(isNpu = true, isAnima = true),
            ModelScanRules.classifyCustomModel(dir, ditSupported = false),
        )
    }

    @Test
    fun classifyFollowsLegacyMarkerPriority() {
        val dir = tmp.newFolder("priority")
        val markers = listOf(
            "ZIMAGE",
            "KLEIN",
            "QWEN_IMAGE_2_1",
            "KREA_2_TURBO",
            "ANIMA",
            "SDXL",
            "finished",
            "npucustom",
        )
        markers.forEach { marker -> File(dir, marker).writeText("") }

        assertEquals(
            CustomModelLayout(isNpu = true, ditKind = "zimage"),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "ZIMAGE").delete()
        assertEquals(
            CustomModelLayout(isNpu = true, ditKind = "klein"),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "KLEIN").delete()
        assertEquals(
            CustomModelLayout(isNpu = true, ditKind = "qwen21"),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "QWEN_IMAGE_2_1").delete()
        assertEquals(
            CustomModelLayout(isNpu = true, ditKind = "krea2turbo"),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "KREA_2_TURBO").delete()
        assertEquals(
            CustomModelLayout(isNpu = true, isAnima = true),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "ANIMA").delete()
        assertEquals(
            CustomModelLayout(isNpu = true, isSdxl = true),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "unet.mnn").writeText("")
        assertEquals(
            CustomModelLayout(isNpu = false, isSdxl = true),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "SDXL").delete()
        assertEquals(
            CustomModelLayout(isNpu = false),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "finished").delete()
        assertEquals(
            CustomModelLayout(isNpu = true),
            ModelScanRules.classifyCustomModel(dir, ditSupported = true),
        )
        File(dir, "npucustom").delete()
        assertNull(ModelScanRules.classifyCustomModel(dir, ditSupported = true))
    }

    @Test
    fun classifySdxlUsesUnetMnnPresenceToChooseCpuOrNpu() {
        val dir = tmp.newFolder("sdxl")
        File(dir, "SDXL").writeText("")
        assertEquals(
            CustomModelLayout(isNpu = true, isSdxl = true),
            ModelScanRules.classifyCustomModel(dir, ditSupported = false),
        )

        File(dir, "unet.mnn").writeText("")
        assertEquals(
            CustomModelLayout(isNpu = false, isSdxl = true),
            ModelScanRules.classifyCustomModel(dir, ditSupported = false),
        )
    }
}
