package io.github.xororz.localdream.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.RemoteHostHistoryStore
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.navigation.popBackStackIfResumed
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.RemoteHostService
import io.github.xororz.localdream.ui.screens.remote.RemoteConnectStateHolder
import io.github.xororz.localdream.ui.screens.remote.RemoteControllerPanel
import io.github.xororz.localdream.ui.screens.remote.RemoteHostPanel
import io.github.xororz.localdream.ui.screens.remote.RemoteScreenShieldOverlay
import kotlinx.coroutines.launch

/**
 * "Device Link" screen: host-mode dashboard (this device is controlled by
 * another one) and controller setup (this device drives a remote host).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(navController: NavController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val remoteRepository = remember { RemoteRepository.getInstance(context) }

    val hostRunning by RemoteHostService.isRunning.collectAsState()
    val servingModelId by BackendService.servingModelId.collectAsState()

    val msgConnectedTo = stringResource(R.string.remote_connected_to)
    val hostHistoryStore = remember { RemoteHostHistoryStore(context) }
    val connectStateHolder = remember(scope, remoteRepository, hostHistoryStore) {
        RemoteConnectStateHolder(
            scope = scope,
            connectAction = remoteRepository::connect,
            loadRecentHosts = hostHistoryStore::load,
            removeRecentHostFromStore = hostHistoryStore::remove,
        )
    }
    val connectState = connectStateHolder.state

    // Pure-black overlay for OLED screens: keeps the device awake (so the
    // control server and backend stay at full performance) while every pixel
    // is off.
    var screenShield by remember { mutableStateOf(false) }

    // Host mode is meant to keep serving while the user leaves the device on
    // this screen; prevent the system from dozing the CPU via screen off.
    val view = LocalView.current
    DisposableEffect(hostRunning) {
        view.keepScreenOn = hostRunning
        onDispose { view.keepScreenOn = false }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    if (screenShield) {
        RemoteScreenShieldOverlay(onExit = { screenShield = false })
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.remote_link)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStackIfResumed() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            stringResource(R.string.back),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        val focusManager = LocalFocusManager.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                // Tapping outside the address field drops its focus (and the
                // keyboard); no ripple, it's not an interactive element.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    focusManager.clearFocus()
                }
                // Keep the focused field above the IME instead of behind it.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // === Host mode (this device runs the models) ===
            RemoteHostPanel(
                hostRunning = hostRunning,
                servingModelId = servingModelId,
                onStartHost = { RemoteHostService.start(context) },
                onStopHost = { RemoteHostService.stop(context) },
                onOpenScreenShield = { screenShield = true },
            )

            // === Controller mode (this device drives a remote host) ===
            RemoteControllerPanel(
                connection = remoteRepository.connection,
                refreshing = remoteRepository.refreshing,
                connectState = connectState,
                onHostInputChange = connectStateHolder::onHostInputChange,
                onConnect = {
                    connectStateHolder.connect { deviceName ->
                        Toast.makeText(
                            context,
                            msgConnectedTo.format(deviceName),
                            Toast.LENGTH_SHORT,
                        ).show()
                        navController.popBackStackIfResumed()
                    }
                },
                onRefresh = {
                    scope.launch { remoteRepository.refresh() }
                },
                onDisconnect = { remoteRepository.disconnect() },
                onSelectRecentHost = connectStateHolder::selectRecentHost,
                onRemoveRecentHost = connectStateHolder::removeRecentHost,
                onScannedHost = { payload -> connectStateHolder.applyScannedHost(payload) },
            )
        }
    }
}
