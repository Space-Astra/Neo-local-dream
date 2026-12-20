package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.ControlledPromptTagTextField
import io.github.xororz.localdream.ui.screens.PromptFieldController

/** Positive and negative prompt inputs with their token counters. */
@Composable
internal fun RunBodyPromptSectionsPromptFields(
    promptField: PromptFieldController,
    negativePromptField: PromptFieldController,
    tagAutocompleteAvailable: Boolean,
) {
    RunBodyPromptSectionsPromptField(
        controller = promptField,
        tagAutocompleteAvailable = tagAutocompleteAvailable,
        label = stringResource(R.string.image_prompt),
    )
    RunBodyPromptSectionsPromptField(
        controller = negativePromptField,
        tagAutocompleteAvailable = tagAutocompleteAvailable,
        label = stringResource(R.string.negative_prompt),
    )
}

@Composable
private fun RunBodyPromptSectionsPromptField(
    controller: PromptFieldController,
    tagAutocompleteAvailable: Boolean,
    label: String,
) {
    val countState = derivePromptCountUiState(
        text = controller.text,
        count = controller.tokenCount,
        max = controller.tokenMax,
    )
    ControlledPromptTagTextField(
        controller = controller,
        autocompleteAvailable = tagAutocompleteAvailable,
        modifier = Modifier.fillMaxWidth(),
        label = {
            PromptCountLabel(
                label = label,
                countLabel = countState.countLabel,
                showCount = countState.showCount,
            )
        },
    )
}

@Composable
private fun PromptCountLabel(
    label: String,
    countLabel: String,
    showCount: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label)
        if (showCount) {
            Spacer(Modifier.width(6.dp))
            Text(countLabel)
        }
    }
}
