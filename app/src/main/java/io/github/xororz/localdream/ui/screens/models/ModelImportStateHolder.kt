package io.github.xororz.localdream.ui.screens.models

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Immutable
data class ExtractByteProgress(val extractedBytes: Long, val totalCompressedBytes: Long, val fraction: Float)

/** Dialog and blocking-overlay state for custom model import / conversion. */
@Immutable
data class ModelImportUiState(
    val showCustomModelDialog: Boolean = false,
    val showCustomNpuModelDialog: Boolean = false,
    val showCustomDitModelDialog: Boolean = false,
    val isConverting: Boolean = false,
    val conversionProgress: String = "",
    val extractByteProgress: ExtractByteProgress? = null,
)

class ModelImportStateHolder {
    var state by mutableStateOf(ModelImportUiState())
        private set

    fun openCustomModelDialog() {
        state = state.copy(showCustomModelDialog = true)
    }

    fun dismissCustomModelDialog() {
        state = state.copy(showCustomModelDialog = false)
    }

    fun openCustomNpuModelDialog() {
        state = state.copy(showCustomNpuModelDialog = true)
    }

    fun dismissCustomNpuModelDialog() {
        state = state.copy(showCustomNpuModelDialog = false)
    }

    fun openCustomDitModelDialog() {
        state = state.copy(showCustomDitModelDialog = true)
    }

    fun dismissCustomDitModelDialog() {
        state = state.copy(showCustomDitModelDialog = false)
    }

    fun startConversion() {
        state = state.copy(isConverting = true)
    }

    fun setConversionProgress(progress: String) {
        state = state.copy(conversionProgress = progress)
    }

    fun finishConversion() {
        state = state.copy(isConverting = false)
    }

    fun startNpuExtraction() {
        state = state.copy(isConverting = true, extractByteProgress = null)
    }

    fun setExtractByteProgress(extractedBytes: Long, totalCompressedBytes: Long, fraction: Float) {
        state = state.copy(
            extractByteProgress = ExtractByteProgress(extractedBytes, totalCompressedBytes, fraction),
        )
    }

    fun finishNpuExtraction() {
        state = state.copy(isConverting = false, extractByteProgress = null)
    }

    fun startDitAssembly(modelName: String) {
        state = state.copy(isConverting = true, conversionProgress = modelName)
    }

    fun finishDitAssembly() {
        state = state.copy(isConverting = false)
    }
}
