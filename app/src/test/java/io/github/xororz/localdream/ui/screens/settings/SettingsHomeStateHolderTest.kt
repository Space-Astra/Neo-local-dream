package io.github.xororz.localdream.ui.screens.settings

import io.github.xororz.localdream.data.ImportResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsHomeStateHolderTest {
    @Test
    fun defaultsMatchLegacyInitialState() {
        val holder = SettingsHomeStateHolder()

        assertEquals(DownloadSourceOption.HUGGING_FACE, holder.selectedSource)
        assertEquals("https://huggingface.co/", holder.currentBaseUrl)
        assertEquals("https://huggingface.co/", holder.tempBaseUrl)
        assertEquals("", holder.remoteCatalogUrlInput)
        assertEquals("", holder.hfTokenInput)
        assertFalse(holder.catalogSyncing)
        assertFalse(holder.showHelpDialog)
        assertFalse(holder.showBackupDialog)
        assertFalse(holder.showCleanTempDialog)
        assertEquals(0L, holder.tempScanBytes)
        assertFalse(holder.tagImportInProgress)
    }

    @Test
    fun applyLoadedPopulatesPreferenceBackedFieldsAndSeedsTempBaseUrl() {
        val holder = SettingsHomeStateHolder()

        holder.applyLoaded(
            selectedSource = DownloadSourceOption.CUSTOM,
            baseUrl = "https://custom.example/",
            remoteCatalogUrl = "https://feeds.example/catalog.json",
            hfToken = "hf_secret",
        )

        assertEquals(DownloadSourceOption.CUSTOM, holder.selectedSource)
        assertEquals("https://custom.example/", holder.currentBaseUrl)
        assertEquals("https://custom.example/", holder.tempBaseUrl)
        assertEquals("https://feeds.example/catalog.json", holder.remoteCatalogUrlInput)
        assertEquals("hf_secret", holder.hfTokenInput)
    }

    @Test
    fun onCustomBaseUrlChangeOnlyUpdatesTempBaseUrl() {
        val holder = SettingsHomeStateHolder()

        holder.onCustomBaseUrlChange("https://draft.example/")

        assertEquals("https://draft.example/", holder.tempBaseUrl)
        assertEquals("https://huggingface.co/", holder.currentBaseUrl)
    }

    @Test
    fun commitCustomBaseUrlIgnoresBlankAndUnchangedInputs() = runBlocking {
        val holder = SettingsHomeStateHolder()
        val events = mutableListOf<String>()

        holder.onCustomBaseUrlChange("")
        holder.commitCustomBaseUrl(
            saveBaseUrl = { events += "save:$it" },
            refreshRepositories = { events += "refresh" },
        )

        holder.onCustomBaseUrlChange("https://huggingface.co/")
        holder.commitCustomBaseUrl(
            saveBaseUrl = { events += "save:$it" },
            refreshRepositories = { events += "refresh" },
        )

        assertTrue(events.isEmpty())
        assertEquals("https://huggingface.co/", holder.currentBaseUrl)
    }

    @Test
    fun commitCustomBaseUrlSavesThenUpdatesCurrentThenRefreshes() = runBlocking {
        val holder = SettingsHomeStateHolder()
        holder.onCustomBaseUrlChange("https://custom.example/")
        val events = mutableListOf<String>()

        holder.commitCustomBaseUrl(
            saveBaseUrl = { url ->
                events += "save:$url"
                assertEquals("https://huggingface.co/", holder.currentBaseUrl)
            },
            refreshRepositories = {
                events += "refresh"
                assertEquals("https://custom.example/", holder.currentBaseUrl)
            },
        )

        assertEquals(listOf("save:https://custom.example/", "refresh"), events)
        assertEquals("https://custom.example/", holder.currentBaseUrl)
        assertEquals("https://custom.example/", holder.tempBaseUrl)
    }

    @Test
    fun selectSourceUpdatesSelectionAndSeedsTempUrl() {
        val holder = SettingsHomeStateHolder()

        holder.selectSource(DownloadSourceOption.HF_MIRROR)
        assertEquals(DownloadSourceOption.HF_MIRROR, holder.selectedSource)
        assertEquals("https://hf-mirror.com/", holder.tempBaseUrl)
        assertEquals("https://huggingface.co/", holder.currentBaseUrl)

        holder.selectSource(DownloadSourceOption.CUSTOM)
        assertEquals(DownloadSourceOption.CUSTOM, holder.selectedSource)
        assertEquals("https://", holder.tempBaseUrl)
        assertEquals("https://huggingface.co/", holder.currentBaseUrl)
    }

    @Test
    fun persistSourceSelectionForCustomOnlyPersistsStoredValue() = runBlocking {
        val holder = SettingsHomeStateHolder()
        holder.selectSource(DownloadSourceOption.CUSTOM)
        holder.onCustomBaseUrlChange("https://custom.example/")
        val events = mutableListOf<String>()

        holder.persistSourceSelection(
            source = DownloadSourceOption.CUSTOM,
            persistSelectedSource = { events += "source:$it" },
            persistBaseUrl = { events += "base:$it" },
            refreshRepositories = { events += "refresh" },
        )

        assertEquals(listOf("source:custom"), events)
        assertEquals("https://huggingface.co/", holder.currentBaseUrl)
        assertEquals("https://custom.example/", holder.tempBaseUrl)
    }

    @Test
    fun persistSourceSelectionForFixedPresetPersistsBothThenRefreshesOnChange() = runBlocking {
        val holder = SettingsHomeStateHolder()
        holder.selectSource(DownloadSourceOption.HF_MIRROR)
        val events = mutableListOf<String>()

        holder.persistSourceSelection(
            source = DownloadSourceOption.HF_MIRROR,
            persistSelectedSource = { events += "source:$it" },
            persistBaseUrl = {
                events += "base:$it"
                assertEquals("https://huggingface.co/", holder.currentBaseUrl)
            },
            refreshRepositories = {
                events += "refresh"
                assertEquals("https://hf-mirror.com/", holder.currentBaseUrl)
            },
        )

        assertEquals(
            listOf("source:hf-mirror", "base:https://hf-mirror.com/", "refresh"),
            events,
        )
        assertEquals("https://hf-mirror.com/", holder.currentBaseUrl)
        assertEquals(DownloadSourceOption.HF_MIRROR, holder.selectedSource)
    }

    @Test
    fun persistSourceSelectionForFixedPresetSkipsRefreshWhenBaseUrlIsUnchanged() = runBlocking {
        val holder = SettingsHomeStateHolder()
        holder.applyLoaded(
            selectedSource = DownloadSourceOption.HUGGING_FACE,
            baseUrl = "https://hf-mirror.com/",
            remoteCatalogUrl = "",
            hfToken = "",
        )
        holder.selectSource(DownloadSourceOption.HF_MIRROR)
        val events = mutableListOf<String>()

        holder.persistSourceSelection(
            source = DownloadSourceOption.HF_MIRROR,
            persistSelectedSource = { events += "source:$it" },
            persistBaseUrl = { events += "base:$it" },
            refreshRepositories = { events += "refresh" },
        )

        assertEquals(listOf("source:hf-mirror", "base:https://hf-mirror.com/"), events)
        assertEquals("https://hf-mirror.com/", holder.currentBaseUrl)
    }

    @Test
    fun remoteCatalogAndTokenInputsUpdateIndependently() {
        val holder = SettingsHomeStateHolder()

        holder.onRemoteCatalogUrlInputChange("https://feeds.example/catalog.json")
        holder.onHfTokenInputChange("hf_secret")
        holder.beginCatalogSync()

        assertEquals("https://feeds.example/catalog.json", holder.remoteCatalogUrlInput)
        assertEquals("hf_secret", holder.hfTokenInput)
        assertTrue(holder.catalogSyncing)

        holder.finishCatalogSync()
        assertFalse(holder.catalogSyncing)

        holder.beginCatalogSync()
        holder.applyRemoteCatalogCleared()

        assertEquals("", holder.remoteCatalogUrlInput)
        assertEquals("hf_secret", holder.hfTokenInput)
        assertFalse(holder.catalogSyncing)
    }

    @Test
    fun hfTokenSaveMessageReflectsCurrentInputAndClearResetsIt() {
        val holder = SettingsHomeStateHolder()

        assertEquals("cleared", holder.hfTokenSaveMessage(savedMessage = "saved", clearedMessage = "cleared"))

        holder.onHfTokenInputChange("   ")
        assertEquals("cleared", holder.hfTokenSaveMessage(savedMessage = "saved", clearedMessage = "cleared"))

        holder.onHfTokenInputChange("hf_secret")
        assertEquals("saved", holder.hfTokenSaveMessage(savedMessage = "saved", clearedMessage = "cleared"))

        holder.clearHfTokenInput()
        assertEquals("", holder.hfTokenInput)
        assertEquals("cleared", holder.hfTokenSaveMessage(savedMessage = "saved", clearedMessage = "cleared"))
    }

    @Test
    fun backupAndHelpDialogsOpenAndDismissIndependently() {
        val holder = SettingsHomeStateHolder()

        holder.requestBackupDialog()
        assertTrue(holder.showBackupDialog)
        assertFalse(holder.showHelpDialog)

        holder.requestHelpDialog()
        assertTrue(holder.showBackupDialog)
        assertTrue(holder.showHelpDialog)

        holder.dismissBackupDialog()
        assertFalse(holder.showBackupDialog)
        assertTrue(holder.showHelpDialog)

        holder.dismissHelpDialog()
        assertFalse(holder.showBackupDialog)
        assertFalse(holder.showHelpDialog)
    }

    @Test
    fun offerCleanTempRejectsNonPositiveBytesWithoutOpeningDialog() {
        val holder = SettingsHomeStateHolder()

        assertFalse(holder.offerCleanTemp(0L))
        assertFalse(holder.offerCleanTemp(-5L))

        assertFalse(holder.showCleanTempDialog)
        assertEquals(0L, holder.tempScanBytes)
    }

    @Test
    fun offerCleanTempStoresPositiveBytesAndShowsDialogUntilDismissed() {
        val holder = SettingsHomeStateHolder()

        assertTrue(holder.offerCleanTemp(4096L))
        assertTrue(holder.showCleanTempDialog)
        assertEquals(4096L, holder.tempScanBytes)

        holder.dismissCleanTempDialog()
        assertFalse(holder.showCleanTempDialog)
        assertEquals(4096L, holder.tempScanBytes)
    }

    @Test
    fun beginTagImportMarksProgressInFlight() {
        val holder = SettingsHomeStateHolder()

        assertFalse(holder.tagImportInProgress)
        holder.beginTagImport()
        assertTrue(holder.tagImportInProgress)
    }

    @Test
    fun completeTagImportSuccessClearsProgressReportsPluralMessageThenRefreshes() = runBlocking {
        val holder = SettingsHomeStateHolder()
        holder.beginTagImport()
        val events = mutableListOf<String>()
        val successCounts = mutableListOf<Int>()
        var shownMessage: String? = null

        holder.completeTagImport(
            import = {
                assertTrue(holder.tagImportInProgress)
                events += "import"
                ImportResult.Success(42)
            },
            successMessage = { lineCount ->
                assertFalse(holder.tagImportInProgress)
                successCounts += lineCount
                "Imported $lineCount rows"
            },
            failureMessage = "Import failed",
            showMessage = { message ->
                assertFalse(holder.tagImportInProgress)
                shownMessage = message
                events += "message:$message"
            },
            refreshInventory = { events += "refresh" },
        )

        assertEquals(listOf(42), successCounts)
        assertEquals("Imported 42 rows", shownMessage)
        assertEquals(listOf("import", "message:Imported 42 rows", "refresh"), events)
        assertFalse(holder.tagImportInProgress)
    }

    @Test
    fun completeTagImportErrorUsesFailureMessageAndStillRefreshes() = runBlocking {
        val holder = SettingsHomeStateHolder()
        holder.beginTagImport()
        val events = mutableListOf<String>()
        var shownMessage: String? = null

        holder.completeTagImport(
            import = {
                events += "import"
                ImportResult.Error("empty")
            },
            successMessage = { error("success formatter must not run for errors") },
            failureMessage = "Import failed",
            showMessage = { message ->
                assertFalse(holder.tagImportInProgress)
                shownMessage = message
                events += "message:$message"
            },
            refreshInventory = { events += "refresh" },
        )

        assertEquals("Import failed", shownMessage)
        assertEquals(listOf("import", "message:Import failed", "refresh"), events)
        assertFalse(holder.tagImportInProgress)
    }

    @Test
    fun resolveTagImportMessageFormatsSuccessAndFailure() {
        assertEquals(
            "Imported 7 rows",
            resolveTagImportMessage(
                result = ImportResult.Success(7),
                successMessage = { "Imported $it rows" },
                failureMessage = "Import failed",
            ),
        )
        assertEquals(
            "Import failed",
            resolveTagImportMessage(
                result = ImportResult.Error("bad csv"),
                successMessage = { "Imported $it rows" },
                failureMessage = "Import failed",
            ),
        )
    }
}
