package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.widget.Toast

/**
 * Shows the shared short-duration failure toast for image-edit actions,
 * formatting the template with the cause message or the unknown-error fallback.
 */
internal fun showRunCleanupActionErrorToast(
    context: Context,
    template: String,
    causeMessage: String?,
    unknownErrorMessage: String,
) {
    Toast.makeText(
        context,
        formatRunCleanupActionError(template, causeMessage, unknownErrorMessage),
        Toast.LENGTH_SHORT,
    ).show()
}
