package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

@Composable
internal fun HistoryFilterPromptSection(
    promptSubstring: String?,
    onPromptChange: (String) -> Unit,
) {
    Section(stringResource(R.string.history_filter_prompt_search)) {
        OutlinedTextField(
            value = promptSubstring ?: "",
            onValueChange = onPromptChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
    }
}
