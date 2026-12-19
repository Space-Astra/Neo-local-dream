package io.github.xororz.localdream.data.model

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelPackageRulesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun markerFileNameMapsKnownDitKindsOnly() {
        assertEquals("ZIMAGE", ModelPackageRules.markerFileName("zimage"))
        assertEquals("KLEIN", ModelPackageRules.markerFileName("klein"))
        assertEquals("QWEN_IMAGE_2_1", ModelPackageRules.markerFileName("qwen21"))
        assertEquals("KREA_2_TURBO", ModelPackageRules.markerFileName("krea2turbo"))
        assertEquals("", ModelPackageRules.markerFileName(""))
        assertEquals("", ModelPackageRules.markerFileName("unknown"))
        assertEquals("", ModelPackageRules.markerFileName("ZIMAGE"))
    }

    @Test
    fun packageLocalNameUsesExplicitLocalPartOrRemoteBasename() {
        assertEquals("local.bin", ModelPackageRules.packageLocalName("repo/path/model.bin|local.bin"))
        assertEquals("model.bin", ModelPackageRules.packageLocalName("repo/path/model.bin"))
        assertEquals("empty.bin", ModelPackageRules.packageLocalName("repo/path/|empty.bin"))
        assertEquals("", ModelPackageRules.packageLocalName("repo/path/model.bin|"))
        assertEquals("", ModelPackageRules.packageLocalName(""))
        assertEquals("b|c", ModelPackageRules.packageLocalName("a|b|c"))
    }

    @Test
    fun allPackageFilesPresentRequiresNonEmptyRegularFiles() {
        val modelDir = tmp.newFolder("model")
        File(modelDir, "a.bin").writeText("weights")
        File(modelDir, "b.bin").writeText("weights")
        File(modelDir, "empty.bin").writeText("")
        File(modelDir, "folder.bin").mkdirs()

        assertFalse(ModelPackageRules.allPackageFilesPresent(modelDir, emptyList()))
        assertTrue(ModelPackageRules.allPackageFilesPresent(modelDir, listOf("remote/a.bin|a.bin", "repo/b.bin")))
        assertFalse(ModelPackageRules.allPackageFilesPresent(modelDir, listOf("a.bin", "missing.bin")))
        assertFalse(ModelPackageRules.allPackageFilesPresent(modelDir, listOf("empty.bin")))
        assertFalse(ModelPackageRules.allPackageFilesPresent(modelDir, listOf("folder.bin")))
    }

    @Test
    fun isDitPackageDownloadedChecksMarkerThenDefaultOrVariantFiles() {
        val modelDir = tmp.newFolder("dit")
        assertFalse(ModelPackageRules.isDitPackageDownloaded(modelDir, "unknown", listOf("model.bin")))
        assertFalse(ModelPackageRules.isDitPackageDownloaded(modelDir, "zimage", listOf("model.bin")))

        File(modelDir, "ZIMAGE").writeText("")
        assertFalse(ModelPackageRules.isDitPackageDownloaded(modelDir, "zimage", emptyList()))

        File(modelDir, "model.bin").writeText("weights")
        assertTrue(ModelPackageRules.isDitPackageDownloaded(modelDir, "zimage", listOf("repo/model.bin|model.bin")))
        assertFalse(ModelPackageRules.isDitPackageDownloaded(modelDir, "zimage", emptyList()))

        File(modelDir, "variant.bin").writeText("weights")
        assertTrue(
            ModelPackageRules.isDitPackageDownloaded(
                modelDir = modelDir,
                ditKind = "zimage",
                packageFiles = listOf("missing.bin"),
                variantPackageFiles = listOf(listOf("missing.bin"), listOf("variant.bin")),
            ),
        )
        assertFalse(
            ModelPackageRules.isDitPackageDownloaded(
                modelDir = modelDir,
                ditKind = "zimage",
                packageFiles = listOf("missing.bin"),
                variantPackageFiles = listOf(listOf("missing.bin")),
            ),
        )
    }

    @Test
    fun isDitPackageDownloadedTreatsMarkerDirectoryAsMissing() {
        val modelDir = tmp.newFolder("dit")
        File(modelDir, "KLEIN").mkdirs()
        File(modelDir, "model.bin").writeText("weights")

        assertFalse(ModelPackageRules.isDitPackageDownloaded(modelDir, "klein", listOf("model.bin")))
    }

    @Test
    fun isModelDownloadedMatchesDirectoryRulesAndCustomShortcut() {
        assertTrue(ModelPackageRules.isModelDownloaded(File(tmp.root, "missing"), isCustom = true))

        val missing = File(tmp.root, "missing")
        assertFalse(ModelPackageRules.isModelDownloaded(missing))
        assertFalse(ModelPackageRules.isModelDownloaded(missing, isCustom = false))

        val emptyDir = tmp.newFolder("empty")
        assertFalse(ModelPackageRules.isModelDownloaded(emptyDir))

        val modelDir = tmp.newFolder("model")
        File(modelDir, "finished").writeText("")
        assertTrue(ModelPackageRules.isModelDownloaded(modelDir))

        val regularFile = tmp.newFile("model.zip")
        assertFalse(ModelPackageRules.isModelDownloaded(regularFile))
    }
}
