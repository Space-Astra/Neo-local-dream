package io.github.xororz.localdream.ui.screens.crop

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

/** Crop screen toolbar with back/cancel and the confirm action. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropEditorTopBar(
    confirmEnabled: Boolean,
    isProcessing: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.crop_image)) },
        navigationIcon = {
            IconButton(onClick = onBack, enabled = !isProcessing) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
        },
        actions = {
            IconButton(
                onClick = onConfirm,
                enabled = confirmEnabled,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.draw_select),
                )
            }
        },
    )
}
