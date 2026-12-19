package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Tracks whether the assets backup dialog is currently open. */
@Stable
class AssetsHomeStateHolder {
    var showBackupDialog by mutableStateOf(false)
        private set

    fun openBackupDialog() {
        showBackupDialog = true
    }

    fun dismissBackupDialog() {
        showBackupDialog = false
    }
}
