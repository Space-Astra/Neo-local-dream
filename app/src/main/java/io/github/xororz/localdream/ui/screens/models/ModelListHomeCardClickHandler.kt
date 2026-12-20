package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.Model

/**
 * Translates a model-card tap into navigation, snackbar, selection or download
 * effects. Device support is resolved lazily through [localDeviceSupported] so
 * remote mode never touches the local hardware check.
 */
internal class ModelListHomeCardClickHandler(
    private val localDeviceSupported: () -> Boolean,
    private val navigateRemote: (String) -> Unit,
    private val navigateLocal: (String) -> Unit,
    private val showRemoteOffline: () -> Unit,
    private val showUnsupportedNpu: () -> Unit,
    private val toggleSelection: (Model) -> Unit,
    private val requestDownload: (Model) -> Unit,
) {
    fun onClick(
        model: Model,
        remoteActive: Boolean,
        remoteOnline: Boolean,
        isSelectionMode: Boolean,
    ) {
        val action = resolveModelCardClick(
            model = model,
            remoteActive = remoteActive,
            remoteOnline = remoteOnline,
            deviceSupported = if (remoteActive) false else localDeviceSupported(),
            isSelectionMode = isSelectionMode,
        )
        when (action) {
            ModelCardClickAction.NAVIGATE_REMOTE -> navigateRemote(model.id)
            ModelCardClickAction.NAVIGATE_LOCAL -> navigateLocal(model.id)
            ModelCardClickAction.SHOW_REMOTE_OFFLINE -> showRemoteOffline()
            ModelCardClickAction.SHOW_UNSUPPORTED_NPU -> showUnsupportedNpu()
            ModelCardClickAction.TOGGLE_SELECTION -> toggleSelection(model)
            ModelCardClickAction.REQUEST_DOWNLOAD -> requestDownload(model)
        }
    }
}
