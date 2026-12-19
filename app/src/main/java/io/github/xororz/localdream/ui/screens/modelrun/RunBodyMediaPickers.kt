package io.github.xororz.localdream.ui.screens.modelrun

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

enum class RunBodyImagePickSource {
    PHOTO_PICKER,
    CONTENT_PICKER,
    REQUEST_STORAGE_PERMISSION,
}

/** SDK/permission routing for picking a base image, kept pure for JVM tests. */
fun resolveRunBodyImagePickSource(
    sdkInt: Int,
    hasReadStoragePermission: Boolean,
): RunBodyImagePickSource = when {
    sdkInt >= 33 -> RunBodyImagePickSource.PHOTO_PICKER
    hasReadStoragePermission -> RunBodyImagePickSource.CONTENT_PICKER
    else -> RunBodyImagePickSource.REQUEST_STORAGE_PERMISSION
}

/**
 * Click routing for the prompt page's image pickers. Holds no Android types:
 * the composable launcher factory below supplies the actual launches and the
 * runtime permission probe.
 */
@Stable
class RunBodyMediaPickerActions(
    private val sdkInt: Int,
    private val hasReadStoragePermission: () -> Boolean,
    private val launchPhotoPicker: () -> Unit,
    private val launchEditPhotoPicker: () -> Unit,
    private val launchEditContentPicker: () -> Unit,
    private val launchContentPicker: () -> Unit,
    private val launchStoragePermissionRequest: () -> Unit,
) {
    fun onAddEditReferencesClick() {
        if (sdkInt >= 33) {
            launchEditPhotoPicker()
        } else {
            launchEditContentPicker()
        }
    }

    fun onSelectImageClick() {
        when (resolveRunBodyImagePickSource(sdkInt, hasReadStoragePermission())) {
            RunBodyImagePickSource.PHOTO_PICKER -> launchPhotoPicker()
            RunBodyImagePickSource.CONTENT_PICKER -> launchContentPicker()
            RunBodyImagePickSource.REQUEST_STORAGE_PERMISSION -> launchStoragePermissionRequest()
        }
    }
}

/**
 * Creates the run screen's photo/content pickers once and returns their click
 * routing. [onBaseImagePicked] opens the crop editor; [onEditReferencesPicked]
 * appends native-edit references. Permission denial shows [mediaPermissionHint].
 */
@Composable
internal fun rememberRunBodyMediaPickers(
    onBaseImagePicked: (Uri) -> Unit,
    onEditReferencesPicked: (List<Uri>) -> Unit,
    mediaPermissionHint: String,
): RunBodyMediaPickerActions {
    val context = LocalContext.current
    val photoPickerLauncher = rememberLauncherForActivityResult(
        PickVisualMedia(),
    ) { uri ->
        uri?.let { onBaseImagePicked(it) }
    }

    val editPhotoPickerLauncher = rememberLauncherForActivityResult(
        PickMultipleVisualMedia(),
    ) { uris -> onEditReferencesPicked(uris) }

    val editContentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents(),
    ) { uris -> onEditReferencesPicked(uris) }

    val contentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let { onBaseImagePicked(it) }
    }

    val requestStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            contentPickerLauncher.launch("image/*")
        } else {
            Toast.makeText(
                context,
                mediaPermissionHint,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    return remember(
        photoPickerLauncher,
        editPhotoPickerLauncher,
        editContentPickerLauncher,
        contentPickerLauncher,
        requestStoragePermissionLauncher,
        context,
        mediaPermissionHint,
    ) {
        RunBodyMediaPickerActions(
            sdkInt = Build.VERSION.SDK_INT,
            hasReadStoragePermission = {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                ) == PackageManager.PERMISSION_GRANTED
            },
            launchPhotoPicker = {
                photoPickerLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            },
            launchEditPhotoPicker = {
                editPhotoPickerLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            },
            launchEditContentPicker = {
                editContentPickerLauncher.launch("image/*")
            },
            launchContentPicker = {
                contentPickerLauncher.launch("image/*")
            },
            launchStoragePermissionRequest = {
                requestStoragePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            },
        )
    }
}
