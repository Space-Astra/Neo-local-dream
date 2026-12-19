package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShare
import io.github.xororz.localdream.utils.ParamShareField
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Immutable snapshot of the run screen's parameter share/import slice: the
 * parameters currently open in the share flow, the pending clipboard import,
 * whether the one-shot startup clipboard probe has already run, and the two
 * persisted share preferences.
 */
@Immutable
data class ShareParamsState(
    val shareSourceParams: GenerationParameters? = null,
    val shareSourceModelId: String? = null,
    val pendingImport: ImportedParams? = null,
    val clipboardImportChecked: Boolean = false,
    val useBase64: Boolean = true,
    val clearClipboardOnImport: Boolean = true,
)

/**
 * Resolves the generation mode carried by a share payload built from the live
 * prompt-page controls. Mirrors the completion handler's precedence: native
 * reference editing wins, then inpaint, then img2img, then txt2img.
 */
fun resolveLiveShareMode(
    supportsReferenceEditing: Boolean,
    hasBaseImage: Boolean,
    hasEditReferences: Boolean,
    isInpaintMode: Boolean,
): GenerationMode = when {
    supportsReferenceEditing && (hasBaseImage || hasEditReferences) -> GenerationMode.EDIT
    isInpaintMode -> GenerationMode.INPAINT
    hasBaseImage -> GenerationMode.IMG2IMG
    else -> GenerationMode.TXT2IMG
}

/**
 * Builds the share payload for the live prompt-page controls. The seed text
 * is parsed leniently (`toLongOrNull`), runtime generation time stays null,
 * and every other field is copied verbatim from the controls.
 */
fun buildLiveShareParameters(
    steps: Int,
    cfg: Float,
    seedText: String,
    prompt: String,
    negativePrompt: String,
    width: Int,
    height: Int,
    runOnCpu: Boolean,
    denoiseStrength: Float,
    useOpenCL: Boolean,
    scheduler: String,
    mode: GenerationMode,
): GenerationParameters = GenerationParameters(
    steps = steps,
    cfg = cfg,
    seed = seedText.toLongOrNull(),
    prompt = prompt,
    negativePrompt = negativePrompt,
    generationTime = null,
    width = width,
    height = height,
    runOnCpu = runOnCpu,
    denoiseStrength = denoiseStrength,
    useOpenCL = useOpenCL,
    scheduler = scheduler,
    mode = mode,
)

/**
 * Gate for the automatic clipboard probe. Local mode waits for the shared
 * backend to report Running; remote mode has no local backend, so readiness
 * there is the health check having finished without error. The probe runs at
 * most once and only after the screen's initial parameters are applied.
 */
fun shouldProbeClipboardForSharedParams(
    alreadyChecked: Boolean,
    hasInitialized: Boolean,
    isRemote: Boolean,
    isCheckingBackend: Boolean,
    hasError: Boolean,
    localBackendRunning: Boolean,
): Boolean {
    if (alreadyChecked || !hasInitialized) return false
    val backendReady = if (isRemote) {
        !isCheckingBackend && !hasError
    } else {
        localBackendRunning
    }
    return backendReady
}

/**
 * Owns the run screen's parameter share/import dialogs and clipboard handoff:
 * the open share source, pending import payload, one-shot startup probe and
 * the persisted share preferences. Android clipboard access, preference
 * persistence and parameter writeback are injected so the flow is JVM-testable.
 */
@Stable
class ShareParamsStateHolder(
    private val scope: CoroutineScope,
    private val persistUseBase64: suspend (Boolean) -> Unit,
    private val persistClearClipboardOnImport: suspend (Boolean) -> Unit,
    private val readClipboardText: () -> String?,
    private val clearClipboardAction: () -> Unit,
    private val applyImportedParams: (ImportedParams, Set<ParamShareField>) -> Unit,
    useBase64Initial: Boolean = true,
    clearClipboardOnImportInitial: Boolean = true,
) {
    var state by mutableStateOf(
        ShareParamsState(
            useBase64 = useBase64Initial,
            clearClipboardOnImport = clearClipboardOnImportInitial,
        ),
    )
        private set

    /** Mirrors the observed preference flows into the snapshot without persisting. */
    fun syncPreferences(useBase64: Boolean, clearClipboardOnImport: Boolean) {
        if (state.useBase64 == useBase64 && state.clearClipboardOnImport == clearClipboardOnImport) {
            return
        }
        state = state.copy(
            useBase64 = useBase64,
            clearClipboardOnImport = clearClipboardOnImport,
        )
    }

    /** Opens the share flow for recorded generation parameters (result / history). */
    fun openShare(params: GenerationParameters, modelId: String?) {
        state = state.copy(
            shareSourceParams = params,
            shareSourceModelId = modelId,
        )
    }

    /** Opens the share flow for the live prompt-page controls. */
    fun openLiveShare(
        modelId: String,
        mode: GenerationMode,
        steps: Int,
        cfg: Float,
        seedText: String,
        prompt: String,
        negativePrompt: String,
        width: Int,
        height: Int,
        runOnCpu: Boolean,
        denoiseStrength: Float,
        useOpenCL: Boolean,
        scheduler: String,
    ) {
        openShare(
            params = buildLiveShareParameters(
                steps = steps,
                cfg = cfg,
                seedText = seedText,
                prompt = prompt,
                negativePrompt = negativePrompt,
                width = width,
                height = height,
                runOnCpu = runOnCpu,
                denoiseStrength = denoiseStrength,
                useOpenCL = useOpenCL,
                scheduler = scheduler,
                mode = mode,
            ),
            modelId = modelId,
        )
    }

    /** Closes the share flow and forgets both the source and its model id. */
    fun dismissShare() {
        state = state.copy(
            shareSourceParams = null,
            shareSourceModelId = null,
        )
    }

    /** ShareParamsFlow reports a successful clipboard copy. */
    fun onShareCopied() {
        state = state.copy(clipboardImportChecked = true)
    }

    fun onUseBase64Changed(value: Boolean) {
        state = state.copy(useBase64 = value)
        scope.launch { persistUseBase64(value) }
    }

    fun onClearClipboardOnImportChanged(value: Boolean) {
        state = state.copy(clearClipboardOnImport = value)
        scope.launch { persistClearClipboardOnImport(value) }
    }

    /**
     * Manual "import from clipboard": decodes the clipboard and either opens
     * the import dialog (also marking the startup probe as handled) or returns
     * false so the caller can show the "no shared params" toast.
     */
    fun importFromClipboard(): Boolean {
        val imported = ParamShare.tryDecode(readClipboardText()) ?: return false
        state = state.copy(
            pendingImport = imported,
            clipboardImportChecked = true,
        )
        return true
    }

    /**
     * One-shot startup probe, triggered once the model is ready. Marks the
     * probe as checked before reading so recompositions never re-read the
     * clipboard; payloads that do not decode are silently ignored.
     */
    fun probeClipboardIfReady(
        hasInitialized: Boolean,
        isRemote: Boolean,
        isCheckingBackend: Boolean,
        hasError: Boolean,
        localBackendRunning: Boolean,
    ) {
        val shouldProbe = shouldProbeClipboardForSharedParams(
            alreadyChecked = state.clipboardImportChecked,
            hasInitialized = hasInitialized,
            isRemote = isRemote,
            isCheckingBackend = isCheckingBackend,
            hasError = hasError,
            localBackendRunning = localBackendRunning,
        )
        if (!shouldProbe) return
        state = state.copy(clipboardImportChecked = true)
        val imported = ParamShare.tryDecode(readClipboardText())
        if (imported != null) {
            state = state.copy(pendingImport = imported)
        }
    }

    /**
     * Applies the selected fields of the pending clipboard import, optionally
     * clears the clipboard, closes the dialog and reports [onApplied] so the
     * screen can show the confirmation toast. No-op when nothing is pending.
     */
    fun applyPendingImport(
        selectedFields: Set<ParamShareField>,
        clearClipboard: Boolean,
        onApplied: () -> Unit = {},
    ) {
        val imported = state.pendingImport ?: return
        applyImportedParams(imported, selectedFields)
        if (clearClipboard) clearClipboardSafely()
        state = state.copy(pendingImport = null)
        onApplied()
    }

    /** Dismisses the pending clipboard import, honoring the clear toggle. */
    fun dismissPendingImport(clearClipboard: Boolean) {
        if (state.pendingImport == null) return
        if (clearClipboard) clearClipboardSafely()
        state = state.copy(pendingImport = null)
    }

    private fun clearClipboardSafely() {
        runCatching { clearClipboardAction() }
    }
}
