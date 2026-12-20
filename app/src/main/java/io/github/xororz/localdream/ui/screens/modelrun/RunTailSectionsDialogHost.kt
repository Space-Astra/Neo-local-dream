package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

/**
 * Dialog host of the run screen: renders the interrupt-generation
 * confirmation while [generationFlow] reports it visible, and on confirm
 * dismisses it before interrupting [generationCoordinator] with the existing
 * "generation interrupted" message.
 */
@Composable
internal fun RunTailSectionsInterruptDialogHost(
    generationFlow: RunGenerationStateHolder,
    generationCoordinator: RunGenerationCoordinator,
) {
    val msgGenerationInterrupted = stringResource(R.string.generation_interrupted)
    RunGenerationInterruptDialogHost(
        visible = generationFlow.state.isInterruptDialogVisible,
        onConfirm = {
            generationFlow.dismissInterruptDialog()
            generationCoordinator.interruptGeneration(msgGenerationInterrupted)
        },
        onDismiss = generationFlow::dismissInterruptDialog,
    )
}
