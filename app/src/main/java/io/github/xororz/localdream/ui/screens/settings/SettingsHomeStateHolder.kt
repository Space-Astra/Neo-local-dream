package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.ImportResult

/** Resolves the toast message shown after importing a tag dictionary CSV. */
internal fun resolveTagImportMessage(
    result: ImportResult,
    successMessage: (Int) -> String,
    failureMessage: String,
): String = when (result) {
    is ImportResult.Success -> successMessage(result.lineCount)
    is ImportResult.Error -> failureMessage
}

/**
 * Owns the remaining Settings home state: download-source inputs, remote
 * catalog inputs, dialog visibility, tag-import progress and the coordination
 * around them. Persistence, repository refreshes and toasts stay behind
 * callbacks so the whole holder is JVM-testable without Android.
 */
@Stable
internal class SettingsHomeStateHolder {
    var selectedSource by mutableStateOf(DownloadSourceOption.HUGGING_FACE)
        private set
    var currentBaseUrl by mutableStateOf(DownloadSourceOption.HUGGING_FACE.selectionBaseUrl)
        private set
    var tempBaseUrl by mutableStateOf(DownloadSourceOption.HUGGING_FACE.selectionBaseUrl)
        private set
    var remoteCatalogUrlInput by mutableStateOf("")
        private set
    var hfTokenInput by mutableStateOf("")
        private set
    var catalogSyncing by mutableStateOf(false)
        private set
    var showHelpDialog by mutableStateOf(false)
        private set
    var showBackupDialog by mutableStateOf(false)
        private set
    var showCleanTempDialog by mutableStateOf(false)
        private set
    var tempScanBytes by mutableLongStateOf(0L)
        private set
    var tagImportInProgress by mutableStateOf(false)
        private set

    /** Applies values loaded from DataStore after the first composition. */
    fun applyLoaded(
        selectedSource: DownloadSourceOption,
        baseUrl: String,
        remoteCatalogUrl: String,
        hfToken: String,
    ) {
        this.selectedSource = selectedSource
        currentBaseUrl = baseUrl
        tempBaseUrl = baseUrl
        remoteCatalogUrlInput = remoteCatalogUrl
        hfTokenInput = hfToken
    }

    fun onCustomBaseUrlChange(value: String) {
        tempBaseUrl = value
    }

    /**
     * Persists a changed custom base URL, then makes it current and refreshes
     * the model repositories. Blank or unchanged URLs are ignored.
     */
    suspend fun commitCustomBaseUrl(
        saveBaseUrl: suspend (String) -> Unit,
        refreshRepositories: suspend () -> Unit,
    ) {
        if (tempBaseUrl.isNotEmpty() && tempBaseUrl != currentBaseUrl) {
            saveBaseUrl(tempBaseUrl)
            currentBaseUrl = tempBaseUrl
            refreshRepositories()
        }
    }

    /** Applies the immediate selection visuals before persistence starts. */
    fun selectSource(source: DownloadSourceOption) {
        selectedSource = source
        tempBaseUrl = source.selectionBaseUrl
    }

    /**
     * Persists [source]; fixed presets also persist their URL and refresh the
     * repositories when the active base URL actually changes.
     */
    suspend fun persistSourceSelection(
        source: DownloadSourceOption,
        persistSelectedSource: suspend (String) -> Unit,
        persistBaseUrl: suspend (String) -> Unit,
        refreshRepositories: suspend () -> Unit,
    ) {
        if (source.isCustom) {
            persistSelectedSource(source.storedValue)
            return
        }
        val newUrl = source.selectionBaseUrl
        persistSelectedSource(source.storedValue)
        persistBaseUrl(newUrl)
        if (currentBaseUrl != newUrl) {
            currentBaseUrl = newUrl
            refreshRepositories()
        }
    }

    fun onRemoteCatalogUrlInputChange(value: String) {
        remoteCatalogUrlInput = value
    }

    fun onHfTokenInputChange(value: String) {
        hfTokenInput = value
    }

    fun beginCatalogSync() {
        catalogSyncing = true
    }

    fun finishCatalogSync() {
        catalogSyncing = false
    }

    /** Clears the URL field and leaves the syncing state after a catalog clear. */
    fun applyRemoteCatalogCleared() {
        remoteCatalogUrlInput = ""
        catalogSyncing = false
    }

    fun clearHfTokenInput() {
        hfTokenInput = ""
    }

    fun hfTokenSaveMessage(savedMessage: String, clearedMessage: String): String = if (hfTokenInput.isBlank()) clearedMessage else savedMessage

    fun requestBackupDialog() {
        showBackupDialog = true
    }

    fun dismissBackupDialog() {
        showBackupDialog = false
    }

    fun requestHelpDialog() {
        showHelpDialog = true
    }

    fun dismissHelpDialog() {
        showHelpDialog = false
    }

    /** Shows the clean-temp confirmation only when there is something to clean. */
    fun offerCleanTemp(bytes: Long): Boolean {
        if (bytes <= 0L) return false
        tempScanBytes = bytes
        showCleanTempDialog = true
        return true
    }

    fun dismissCleanTempDialog() {
        showCleanTempDialog = false
    }

    fun beginTagImport() {
        tagImportInProgress = true
    }

    /**
     * Runs one CSV import while progress is already set by [beginTagImport],
     * clears progress afterwards, reports the resolved toast and refreshes the
     * inventory.
     */
    suspend fun completeTagImport(
        import: suspend () -> ImportResult,
        successMessage: (Int) -> String,
        failureMessage: String,
        showMessage: (String) -> Unit,
        refreshInventory: suspend () -> Unit,
    ) {
        val result = import()
        tagImportInProgress = false
        showMessage(resolveTagImportMessage(result, successMessage, failureMessage))
        refreshInventory()
    }
}
