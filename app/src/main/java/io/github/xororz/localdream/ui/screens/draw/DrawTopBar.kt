package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DrawTopBar(
    isSaving: Boolean,
    onNavigateBack: () -> Unit,
    onDone: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.draw_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, enabled = !isSaving) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
        },
        actions = {
            Button(
                onClick = onDone,
                enabled = !isSaving,
            ) { Text(stringResource(R.string.draw_done)) }
        },
    )
}
