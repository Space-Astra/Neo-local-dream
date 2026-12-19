package io.github.xororz.localdream.ui.screens.customdit

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.xororz.localdream.ui.screens.DitSlotSource

/**
 * Remembers an OpenDocument launcher for one DiT component slot and returns an
 * onClick-style launcher requesting any file type.
 */
@Composable
internal fun rememberCustomDitLocalUriPicker(
    context: Context,
    onPicked: (DitSlotSource.LocalUri) -> Unit,
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onPicked(DitSlotSource.LocalUri(uri, queryUriDisplayName(context, uri)))
        }
    }
    return remember(launcher) {
        { launcher.launch(arrayOf("*/*")) }
    }
}

private fun queryUriDisplayName(context: Context, uri: Uri): String = context.contentResolver
    .query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"
