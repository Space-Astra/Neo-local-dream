package io.github.xororz.localdream.ui.screens.modelrun

import android.content.ClipboardManager
import android.content.Context

/** Reads the first clipboard item as text, or null when the clipboard is empty/unavailable. */
internal fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    return clipboard?.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(context)
        ?.toString()
}

/** Clears the primary clipboard; the holder wraps this call so failures stay ignored. */
internal fun clearPrimaryClipboard(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    // Build.VERSION_CODES.P is API 28 and minSdk is 28, so the legacy
    // setPrimaryClip(empty) fallback is unreachable.
    clipboard?.clearPrimaryClip()
}
