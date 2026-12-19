package io.github.xororz.localdream.ui.screens.assets

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetsHomeStateHolderTest {
    @Test
    fun backupDialog_startsHidden() {
        val holder = AssetsHomeStateHolder()

        assertFalse(holder.showBackupDialog)
    }

    @Test
    fun openBackupDialog_showsDialog() {
        val holder = AssetsHomeStateHolder()

        holder.openBackupDialog()

        assertTrue(holder.showBackupDialog)
    }

    @Test
    fun dismissBackupDialog_hidesDialogAndIsIdempotent() {
        val holder = AssetsHomeStateHolder()
        holder.openBackupDialog()

        holder.dismissBackupDialog()
        holder.dismissBackupDialog()

        assertFalse(holder.showBackupDialog)

        holder.openBackupDialog()
        assertTrue(holder.showBackupDialog)
    }
}
