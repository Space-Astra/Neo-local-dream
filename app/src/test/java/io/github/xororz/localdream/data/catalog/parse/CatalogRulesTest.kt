package io.github.xororz.localdream.data.catalog.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogRulesTest {
    @Test
    fun idsAndLocalFileNamesRejectTraversalAndSeparators() {
        assertTrue(CatalogRules.isValidId("a"))
        assertTrue(CatalogRules.isValidId("Model_1.0-beta"))
        assertTrue(CatalogRules.isValidId("a".repeat(64)))
        assertFalse(CatalogRules.isValidId(""))
        assertFalse(CatalogRules.isValidId(".hidden"))
        assertFalse(CatalogRules.isValidId("a".repeat(65)))
        assertFalse(CatalogRules.isValidId("model..id"))
        assertFalse(CatalogRules.isValidId("../model"))
        assertFalse(CatalogRules.isValidId("org/model"))
        assertFalse(CatalogRules.isValidId("org\\model"))

        assertTrue(CatalogRules.isValidLocalFileName("upscaler.bin"))
        assertTrue(CatalogRules.isValidLocalFileName("a".repeat(128)))
        assertFalse(CatalogRules.isValidLocalFileName(""))
        assertFalse(CatalogRules.isValidLocalFileName("."))
        assertFalse(CatalogRules.isValidLocalFileName(".."))
        assertFalse(CatalogRules.isValidLocalFileName(".hidden"))
        assertFalse(CatalogRules.isValidLocalFileName("a..bin"))
        assertFalse(CatalogRules.isValidLocalFileName("a".repeat(129)))
        assertFalse(CatalogRules.isValidLocalFileName("dir/a.bin"))
        assertFalse(CatalogRules.isValidLocalFileName("dir\\a.bin"))
    }

    @Test
    fun relativeRemotePathAllowsOnlySafeSegmentsAndExpectedChipsetPlaceholder() {
        assertTrue(CatalogRules.isValidRelativeRemotePath("org/repo/model.bin", allowChipsetPlaceholder = false))
        assertTrue(CatalogRules.isValidRelativeRemotePath("org/{chipset}/model.bin", allowChipsetPlaceholder = true))
        assertTrue(CatalogRules.isValidRelativeRemotePath("{chipset}/{chipset}.bin", allowChipsetPlaceholder = true))

        assertFalse(CatalogRules.isValidRelativeRemotePath("org/{chipset}/model.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/{arch}/model.bin", allowChipsetPlaceholder = true))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/{CHIPSET}/model.bin", allowChipsetPlaceholder = true))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/{chipset/model.bin", allowChipsetPlaceholder = true))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/chipset}/model.bin", allowChipsetPlaceholder = true))
        assertFalse(CatalogRules.isValidRelativeRemotePath("", allowChipsetPlaceholder = true))
        assertFalse(CatalogRules.isValidRelativeRemotePath("   ", allowChipsetPlaceholder = true))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/ repo/model.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/repo\n/model.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org\\repo\\model.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("https://evil/model.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("/org/repo/model.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/repo/model.bin?x=1", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/repo/model.bin#frag", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("model.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org//repo/model.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/./repo.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/../repo.bin", allowChipsetPlaceholder = false))
        assertFalse(CatalogRules.isValidRelativeRemotePath("org/a..b/repo.bin", allowChipsetPlaceholder = false))
    }

    @Test
    fun sharedKeysAndSha256FollowExactPatterns() {
        assertTrue(CatalogRules.isValidSharedKey(null))
        assertTrue(CatalogRules.isValidSharedKey("shared.v1-a_b"))
        assertTrue(CatalogRules.isValidSharedKey("a".repeat(64)))
        assertFalse(CatalogRules.isValidSharedKey(""))
        assertFalse(CatalogRules.isValidSharedKey("Shared"))
        assertFalse(CatalogRules.isValidSharedKey(".hidden"))
        assertFalse(CatalogRules.isValidSharedKey("a".repeat(65)))
        assertFalse(CatalogRules.isValidSharedKey("a..b"))
        assertFalse(CatalogRules.isValidSharedKey("../a"))

        val lower = "0123456789abcdef".repeat(4)
        val upper = "0123456789ABCDEF".repeat(4)
        assertTrue(CatalogRules.isValidSha256(null))
        assertTrue(CatalogRules.isValidSha256(lower))
        assertTrue(CatalogRules.isValidSha256(upper))
        assertFalse(CatalogRules.isValidSha256(""))
        assertFalse(CatalogRules.isValidSha256(lower.dropLast(1)))
        assertFalse(CatalogRules.isValidSha256("${lower}a"))
        assertFalse(CatalogRules.isValidSha256("g${lower.drop(1)}"))
        assertNull(CatalogRules.normalizedSha256(null))
        assertEquals(lower, CatalogRules.normalizedSha256(upper))
    }

    @Test
    fun expandChipsetUsesSafeSuffixOrFallsBackToMin() {
        assertEquals(
            "models/8gen2/model.bin",
            CatalogRules.expandChipsetPlaceholder("models/{chipset}/model.bin", "8gen2"),
        )
        assertEquals(
            "models/min/model.bin",
            CatalogRules.expandChipsetPlaceholder("models/{chipset}/model.bin", "../bad"),
        )
        assertEquals(
            "models/min/model.bin",
            CatalogRules.expandChipsetPlaceholder("models/{chipset}/model.bin", "bad/suffix"),
        )
        assertEquals(
            "models/min/model.bin",
            CatalogRules.expandChipsetPlaceholder("models/{chipset}/model.bin", ""),
        )
        assertEquals(
            "models/min/model.bin",
            CatalogRules.expandChipsetPlaceholder("models/{chipset}/model.bin", "."),
        )
        assertEquals(
            "models/8gen2/8gen2.bin",
            CatalogRules.expandChipsetPlaceholder("models/{chipset}/{chipset}.bin", "8gen2"),
        )
        assertEquals(
            "models/plain.bin",
            CatalogRules.expandChipsetPlaceholder("models/plain.bin", "8gen2"),
        )
    }

    @Test
    fun wireNormalizationAndFieldDefaultsCoverBounds() {
        assertEquals("zimage", CatalogRules.normalizeWireValue("  ZImage \t"))
        assertEquals("krea2turbo", CatalogRules.normalizeWireValue("KREA2TURBO"))
        assertEquals("1GB", CatalogRules.normalizedApproximateSize(""))
        assertEquals("1GB", CatalogRules.normalizedApproximateSize("   "))
        assertEquals("2.5GB", CatalogRules.normalizedApproximateSize(" 2.5GB "))
        assertEquals(256, CatalogRules.normalizedGenerationSize(255))
        assertEquals(256, CatalogRules.normalizedGenerationSize(-7))
        assertEquals(512, CatalogRules.normalizedGenerationSize(512))
        assertEquals(2048, CatalogRules.normalizedGenerationSize(4096))
        assertEquals("default", CatalogRules.normalizedVariantLabel("   ", "default"))
        assertEquals("Conv Rot", CatalogRules.normalizedVariantLabel("  Conv Rot  ", "convrot"))
    }

    @Test
    fun defaultsSanitizersClampRangesAndFilterSchedulers() {
        val validSchedulers = listOf(
            "dpm",
            "dpm_karras",
            "dpm_sde",
            "dpm_sde_karras",
            "euler",
            "euler_karras",
            "euler_a",
            "euler_a_karras",
            "lcm",
        )
        validSchedulers.forEach { scheduler ->
            assertEquals(scheduler, CatalogRules.sanitizeScheduler(scheduler))
        }
        assertNull(CatalogRules.sanitizeScheduler(null))
        assertNull(CatalogRules.sanitizeScheduler(""))
        assertNull(CatalogRules.sanitizeScheduler("DPM"))
        assertNull(CatalogRules.sanitizeScheduler("heun"))

        assertNull(CatalogRules.sanitizeSteps(null))
        assertEquals(1f, CatalogRules.sanitizeSteps(0.4f))
        assertEquals(12.5f, CatalogRules.sanitizeSteps(12.5f))
        assertEquals(50f, CatalogRules.sanitizeSteps(51f))
        assertNull(CatalogRules.sanitizeCfg(null))
        assertEquals(1f, CatalogRules.sanitizeCfg(0f))
        assertEquals(7.25f, CatalogRules.sanitizeCfg(7.25f))
        assertEquals(30f, CatalogRules.sanitizeCfg(31f))
        assertNull(CatalogRules.sanitizeDenoiseStrength(null))
        assertEquals(0f, CatalogRules.sanitizeDenoiseStrength(-0.1f))
        assertEquals(0.5f, CatalogRules.sanitizeDenoiseStrength(0.5f))
        assertEquals(1f, CatalogRules.sanitizeDenoiseStrength(1.1f))
    }

    @Test
    fun ditCompatibilityMarkerAndSourceRulesReturnStableReasons() {
        assertNull(CatalogRules.ditKindError("zimage", "zimage"))
        assertNull(CatalogRules.ditKindError("krea2turbo", "krea2turbo"))
        assertNull(CatalogRules.ditKindError("sdxl", ""))
        assertEquals(
            "DiT backend 'zimage' must declare matching ditKind",
            CatalogRules.ditKindError("zimage", ""),
        )
        assertEquals(
            "DiT backend 'zimage' must declare matching ditKind",
            CatalogRules.ditKindError("zimage", "klein"),
        )
        assertEquals(
            "Non-DiT backend 'sdxl' must not declare ditKind",
            CatalogRules.ditKindError("sdxl", "zimage"),
        )

        assertNull(CatalogRules.markerFileError(""))
        assertNull(CatalogRules.markerFileError("ZIMAGE"))
        assertNull(CatalogRules.markerFileError("finished"))
        assertEquals("Unsupported markerFile 'zimage'", CatalogRules.markerFileError("zimage"))

        assertNull(
            CatalogRules.modelSourcesError("zimage", hasVariants = true, markerFile = "ZIMAGE", fileUri = ""),
        )
        assertEquals(
            "DiT model requires at least one variant",
            CatalogRules.modelSourcesError("klein", hasVariants = false, markerFile = "KLEIN", fileUri = "org/repo/a.bin"),
        )
        assertEquals(
            "DiT model requires markerFile",
            CatalogRules.modelSourcesError("qwen21", hasVariants = true, markerFile = "", fileUri = "org/repo/a.bin"),
        )
        assertNull(
            CatalogRules.modelSourcesError("sd15cpu", hasVariants = false, markerFile = "", fileUri = "org/repo/a.zip"),
        )
        assertNull(
            CatalogRules.modelSourcesError(
                "sdxl",
                hasVariants = false,
                markerFile = "",
                fileUri = "org/{chipset}/a.zip",
            ),
        )
        assertEquals(
            "Invalid fileUri 'https://evil/a.zip'",
            CatalogRules.modelSourcesError("sd15cpu", hasVariants = false, markerFile = "", fileUri = "https://evil/a.zip"),
        )
        assertNull(
            CatalogRules.modelSourcesError("sd15cpu", hasVariants = true, markerFile = "", fileUri = "https://evil/a.zip"),
        )
    }

    @Test
    fun safeRemoteFeedUrlRequiresHttpsWithNonBlankHost() {
        assertTrue(CatalogRules.isSafeRemoteFeedUrl("https://raw.githubusercontent.com/org/repo/main/catalog.json"))
        assertTrue(CatalogRules.isSafeRemoteFeedUrl("  HTTPS://example.com/catalog.json  "))
        assertFalse(CatalogRules.isSafeRemoteFeedUrl("http://insecure.example/catalog.json"))
        assertFalse(CatalogRules.isSafeRemoteFeedUrl("file:///etc/passwd"))
        assertFalse(CatalogRules.isSafeRemoteFeedUrl("javascript:alert(1)"))
        assertFalse(CatalogRules.isSafeRemoteFeedUrl("https://bad host/catalog.json"))
        assertFalse(CatalogRules.isSafeRemoteFeedUrl("https:///catalog.json"))
        assertFalse(CatalogRules.isSafeRemoteFeedUrl("https://example.com/ca\u0001talog.json"))
        assertFalse(CatalogRules.isSafeRemoteFeedUrl(""))
        assertFalse(CatalogRules.isSafeRemoteFeedUrl("   "))
    }
}
