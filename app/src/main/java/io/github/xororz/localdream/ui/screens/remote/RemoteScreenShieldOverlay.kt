package io.github.xororz.localdream.ui.screens.remote

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.xororz.localdream.R
import kotlinx.coroutines.delay

// How long the shield's exit hint stays visible before fading to full black.
private const val HINT_HIDE_DELAY_MS = 5_000L

/**
 * Full-screen pure-black overlay for host mode on OLED screens: the window
 * stays on (keepScreenOn is held by the screen underneath), so the control
 * server and backend keep full performance, while every pixel is off.
 * Tap or back dismisses it.
 */
@Composable
fun RemoteScreenShieldOverlay(onExit: () -> Unit) {
    Dialog(
        onDismissRequest = onExit,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // Immersive mode on the dialog's own window: hide the status bar and
        // the navigation bar (gesture pill) so no pixel stays lit, and keep
        // the screen on ourselves (the activity window's keepScreenOn flag
        // belongs to the window below this one).
        val dialogView = LocalView.current
        DisposableEffect(Unit) {
            dialogView.keepScreenOn = true
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            val controller = window?.let { WindowInsetsControllerCompat(it, dialogView) }
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            onDispose {
                dialogView.keepScreenOn = false
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        // The exit hint itself fades out after a few seconds so the panel
        // ends up fully black; tapping anywhere still exits.
        var hintVisible by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(HINT_HIDE_DELAY_MS)
            hintVisible = false
        }
        // Intentionally literal black/white: this is an OLED power/burn-in
        // shield that must be pure black in every theme, not a themed surface.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onExit,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = hintVisible,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Text(
                    stringResource(R.string.remote_screen_shield_exit),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.padding(bottom = 48.dp),
                )
            }
        }
    }
}
