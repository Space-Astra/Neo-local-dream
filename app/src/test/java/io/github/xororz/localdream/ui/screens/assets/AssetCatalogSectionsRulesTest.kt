package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.ImportResult
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetCatalogSectionsRulesTest {
    @Test
    fun importOutcome_successKeepsFileStemWithoutExtension() {
        val file = File("/models/embeddings/character-style.pt")

        val outcome = assetCatalogImportOutcome(Result.success(file), unknownError = "unknown error")

        assertEquals(AssetCatalogImportOutcome.Imported("character-style"), outcome)
    }

    @Test
    fun importOutcome_failureKeepsRepositoryMessage() {
        val outcome = assetCatalogImportOutcome(
            Result.failure(IllegalStateException("copy failed")),
            unknownError = "unknown error",
        )

        assertEquals(AssetCatalogImportOutcome.Failed("copy failed"), outcome)
    }

    @Test
    fun importOutcome_failureWithoutMessageUsesUnknownErrorFallback() {
        val outcome = assetCatalogImportOutcome(
            Result.failure(IllegalStateException()),
            unknownError = "unknown error",
        )

        assertEquals(AssetCatalogImportOutcome.Failed("unknown error"), outcome)
    }

    @Test
    fun importOutcome_failureWithBlankMessageDoesNotUseFallback() {
        val outcome = assetCatalogImportOutcome(
            Result.failure(IllegalStateException("")),
            unknownError = "unknown error",
        )

        assertEquals(AssetCatalogImportOutcome.Failed(""), outcome)
    }

    @Test
    fun presetImport_nullEmptyAndBlankClipboardAreRejected() {
        assertNull(prepareAssetCatalogPresetImport(0, null))
        assertNull(prepareAssetCatalogPresetImport(2, ""))
        assertNull(prepareAssetCatalogPresetImport(2, "   \n\t "))
    }

    @Test
    fun presetImport_usesNextSlotNameAndPreservesPayloadWhitespace() {
        val raw = "  [LocalDream]{\"steps\":20}  "

        val request = prepareAssetCatalogPresetImport(existingPresetCount = 3, rawClipboard = raw)

        assertEquals(AssetCatalogPresetImportRequest(name = "Preset 4", rawClipboard = raw), request)
    }

    @Test
    fun presetImport_firstSlotUsesPresetOne() {
        val request = prepareAssetCatalogPresetImport(existingPresetCount = 0, rawClipboard = "params")

        assertEquals("Preset 1", request?.name)
        assertEquals("params", request?.rawClipboard)
    }

    @Test
    fun tagImportLineCount_returnsCountForSuccessOnly() {
        assertEquals(42, assetCatalogTagImportLineCount(ImportResult.Success(42)))
        assertNull(assetCatalogTagImportLineCount(ImportResult.Error("bad csv")))
    }
}
