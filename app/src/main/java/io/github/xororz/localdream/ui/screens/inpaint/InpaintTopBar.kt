package io.github.xororz.localdream.ui.screens.inpaint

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InpaintTopBar(
    confirmEnabled: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.set_inpaint_area)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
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
                    contentDescription = "Complete Marking",
                )
            }
        },
    )
}
