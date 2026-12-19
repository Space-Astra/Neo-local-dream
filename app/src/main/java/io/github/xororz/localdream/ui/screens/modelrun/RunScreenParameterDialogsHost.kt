package io.github.xororz.localdream.ui.screens.modelrun

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.ui.screens.AdvancedSettingsDialog
import io.github.xororz.localdream.ui.screens.CustomAspectRatioDialog
import io.github.xororz.localdream.ui.screens.ModelRunConfirmDialog

/**
 * Explicit-parameter host for the run screen's parameter panels and dialogs:
 * GPU runtime warning, custom aspect ratio input, resolution-switch confirm,
 * reset confirm, advanced settings, parameter quick edit and share/import
 * dialogs. State stays in [RunScreenDialogsStateHolder] / the parameter and
 * share holders; this composable only wires user intent to them.
 */
@Composable
internal fun RunScreenParameterDialogsHost(
    dialogs: RunScreenDialogsState,
    holder: RunScreenDialogsStateHolder,
    parameterState: GenerationParameterStateHolder,
    shareParamsHolder: ShareParamsStateHolder,
    isSdxl: Boolean,
    isDit: Boolean,
    runOnCpu: Boolean,
    useImg2img: Boolean,
    isRunning: Boolean,
    returnedSeed: Long?,
    modelDefaults: GenerationDefaults?,
    onClearImg2imgState: () -> Unit,
    onRestartBackendForResolution: (Resolution) -> Unit,
    onImportFromClipboard: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    val msgImportApplied = stringResource(R.string.import_applied)

    val steps by parameterState.stepsState
    val cfg by parameterState.cfgState
    val seed by parameterState.seedState
    val denoiseStrength by parameterState.denoiseStrengthState
    val useOpenCL by parameterState.useOpenClState
    val batchCounts by parameterState.batchCountsState
    val scheduler by parameterState.schedulerState
    val aspectRatio by parameterState.aspectRatioState
    val currentWidth by parameterState.widthState
    val currentHeight by parameterState.heightState

    if (dialogs.showOpenClWarningDialog) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.gpu_runtime_warning_title),
            text = stringResource(R.string.opencl_warning),
            onConfirm = {
                if (holder.confirmOpenClWarning()) {
                    parameterState.onUseOpenClChange(true)
                }
            },
            onDismiss = holder::dismissOpenClWarning,
        )
    }

    if (dialogs.showCustomAspectRatioDialog) {
        CustomAspectRatioDialog(
            onConfirm = { newRatio ->
                if (parameterState.applyAspectRatio(newRatio)) {
                    onClearImg2imgState()
                }
                holder.dismissCustomAspectRatio()
            },
            onDismiss = holder::dismissCustomAspectRatio,
        )
    }

    if (dialogs.showResolutionChangeDialog && dialogs.pendingResolution != null) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.switch_resolution),
            text = stringResource(R.string.switch_resolution_hint),
            onConfirm = {
                holder.confirmResolutionChange()?.let { resolution ->
                    // Check aspect ratio change before switching the canvas.
                    if (resolutionChangesAspectRatio(currentWidth, currentHeight, resolution)) {
                        onClearImg2imgState()
                    }
                    parameterState.applyResolution(resolution.width, resolution.height)
                    onRestartBackendForResolution(resolution)
                }
            },
            onDismiss = holder::dismissResolutionChange,
        )
    }

    if (dialogs.showResetConfirmDialog) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.reset),
            text = stringResource(R.string.reset_hint),
            destructiveConfirm = true,
            onConfirm = {
                holder.confirmReset()
                parameterState.applyResetDefaults(
                    defaults = modelDefaults ?: GenerationDefaults.GLOBAL,
                    usesFixedCanvas = isSdxl,
                    runOnCpu = runOnCpu,
                    isDit = isDit,
                )
            },
            onDismiss = holder::dismissReset,
        )
    }

    if (dialogs.showAdvancedSettings) {
        AdvancedSettingsDialog(
            isSdxl = isSdxl,
            isDit = isDit,
            onDitWidthChange = parameterState::onDitWidthChange,
            onDitHeightChange = parameterState::onDitHeightChange,
            runOnCpu = runOnCpu,
            useImg2img = useImg2img,
            isRunning = isRunning,
            aspectRatio = aspectRatio,
            availableResolutions = dialogs.availableResolutions,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            scheduler = scheduler,
            steps = steps,
            cfg = cfg,
            useOpenCL = useOpenCL,
            batchCounts = batchCounts,
            denoiseStrength = denoiseStrength,
            seed = seed,
            returnedSeed = returnedSeed,
            onAspectRatioSelected = { ratio ->
                if (!isRunning && parameterState.applyAspectRatio(ratio)) {
                    onClearImg2imgState()
                }
            },
            onCustomAspectRatioClick = { holder.requestCustomAspectRatio(isRunning) },
            onResolutionSelected = { resolution ->
                holder.requestResolutionChange(
                    isRunning = isRunning,
                    currentWidth = currentWidth,
                    currentHeight = currentHeight,
                    resolution = resolution,
                )
            },
            onSchedulerChange = parameterState::onSchedulerChange,
            onStepsChange = parameterState::onStepsChange,
            onCfgChange = parameterState::onCfgChange,
            onSizeChange = parameterState::onSizeChange,
            onCpuSelected = { parameterState.onUseOpenClChange(false) },
            onGpuSelected = holder::openOpenClWarning,
            onBatchCountsChange = parameterState::onBatchCountsChange,
            onDenoiseStrengthChange = parameterState::onDenoiseStrengthChange,
            onSeedChange = parameterState::onSeedChange,
            onUseLastSeed = { parameterState.onUseLastSeed(returnedSeed) },
            onImportFromClipboard = onImportFromClipboard,
            onShare = onShare,
            onReset = holder::requestReset,
            onDismiss = holder::dismissAdvancedSettings,
        )
    }

    dialogs.quickEditField?.let { field ->
        ParameterQuickEditSheet(
            field = field,
            steps = steps,
            cfg = cfg,
            batchCounts = batchCounts,
            denoiseStrength = denoiseStrength,
            seed = seed,
            returnedSeed = returnedSeed,
            scheduler = scheduler,
            onStepsChange = parameterState::onStepsChange,
            onCfgChange = parameterState::onCfgChange,
            onBatchCountsChange = { value -> parameterState.onBatchCountsChange(value.toFloat()) },
            onDenoiseStrengthChange = parameterState::onDenoiseStrengthChange,
            onSeedChange = parameterState::onSeedChange,
            onSchedulerChange = parameterState::onSchedulerChange,
            onDismiss = holder::dismissQuickEdit,
        )
    }

    ShareParamsDialogHost(
        state = shareParamsHolder.state,
        onUseBase64Changed = shareParamsHolder::onUseBase64Changed,
        onCopied = shareParamsHolder::onShareCopied,
        onDismiss = shareParamsHolder::dismissShare,
    )

    ImportSharedParamsDialogHost(
        state = shareParamsHolder.state,
        onClearClipboardChanged = shareParamsHolder::onClearClipboardOnImportChanged,
        onApply = { selectedFields, clearClipboard ->
            shareParamsHolder.applyPendingImport(selectedFields, clearClipboard) {
                Toast.makeText(
                    context,
                    msgImportApplied,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onDismiss = shareParamsHolder::dismissPendingImport,
    )
}
