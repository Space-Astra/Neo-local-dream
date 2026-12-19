package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Test

class RunBodyMediaPickerRulesTest {
    @Test
    fun resolveSource_usesPhotoPickerOnAndroid13AndNewerRegardlessOfPermission() {
        assertEquals(RunBodyImagePickSource.PHOTO_PICKER, resolveRunBodyImagePickSource(33, false))
        assertEquals(RunBodyImagePickSource.PHOTO_PICKER, resolveRunBodyImagePickSource(34, true))
        assertEquals(RunBodyImagePickSource.PHOTO_PICKER, resolveRunBodyImagePickSource(100, false))
    }

    @Test
    fun resolveSource_belowAndroid13UsesContentPickerOnlyWithReadPermission() {
        assertEquals(RunBodyImagePickSource.CONTENT_PICKER, resolveRunBodyImagePickSource(32, true))
        assertEquals(
            RunBodyImagePickSource.REQUEST_STORAGE_PERMISSION,
            resolveRunBodyImagePickSource(32, false),
        )
        assertEquals(RunBodyImagePickSource.CONTENT_PICKER, resolveRunBodyImagePickSource(26, true))
        assertEquals(
            RunBodyImagePickSource.REQUEST_STORAGE_PERMISSION,
            resolveRunBodyImagePickSource(23, false),
        )
    }

    private class FakeLaunchers(sdkInt: Int, var granted: Boolean) {
        val launched = mutableListOf<String>()
        val actions = RunBodyMediaPickerActions(
            sdkInt = sdkInt,
            hasReadStoragePermission = { granted },
            launchPhotoPicker = { launched += "photo" },
            launchEditPhotoPicker = { launched += "edit_photo" },
            launchEditContentPicker = { launched += "edit_content" },
            launchContentPicker = { launched += "content" },
            launchStoragePermissionRequest = { launched += "permission" },
        )
    }

    @Test
    fun selectImageClick_routesPhotoPickerOnModernSdks() {
        val fake = FakeLaunchers(sdkInt = 33, granted = false)

        fake.actions.onSelectImageClick()

        assertEquals(listOf("photo"), fake.launched)
    }

    @Test
    fun selectImageClick_rechecksPermissionAtClickTimeOnLegacySdks() {
        val fake = FakeLaunchers(sdkInt = 32, granted = false)

        fake.actions.onSelectImageClick()
        assertEquals(listOf("permission"), fake.launched)

        fake.granted = true
        fake.actions.onSelectImageClick()
        assertEquals(listOf("permission", "content"), fake.launched)
    }

    @Test
    fun addReferencesClick_usesMultiPickerBySdkLevel() {
        val modern = FakeLaunchers(sdkInt = 33, granted = false)
        modern.actions.onAddEditReferencesClick()
        assertEquals(listOf("edit_photo"), modern.launched)

        val legacy = FakeLaunchers(sdkInt = 32, granted = false)
        legacy.actions.onAddEditReferencesClick()
        assertEquals(listOf("edit_content"), legacy.launched)
    }
}
