package io.github.xororz.localdream.ui.screens.assets

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.service.ModelDownloadService
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetsScreen(
    onNavigateToModels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inventoryRepo = remember { AssetInventoryRepository.getInstance(context) }
    val presetRepo = remember { PresetRepository(context) }
    val tagRepo = remember { TagAutocompleteRepository.getInstance(context) }

    val snapshot by inventoryRepo.snapshot.collectAsState()
    val isScanning by inventoryRepo.isScanning.collectAsState()
    val downloadState by ModelDownloadService.downloadState.collectAsState()
    val presets by presetRepo.observePresets().collectAsState(initial = emptyList())
    val tagState by tagRepo.state.collectAsState()

    val dialogState = remember { AssetsHomeStateHolder() }

    // Rescan whenever the Assets screen resumes (first entry, returning from
    // generation/model pages, or coming back from background) so storage
    // numbers never stay stuck on a stale snapshot.
    LifecycleResumeEffect(inventoryRepo) {
        scope.launch { inventoryRepo.refresh() }
        onPauseOrDispose { }
    }

    LaunchedEffect(downloadState) {
        if (assetsHomeShouldRefreshOnDownloadState(downloadState)) {
            inventoryRepo.refresh()
        }
    }

    val pagerState = rememberPagerState(pageCount = { assetsHomeTabs.size })
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val msgFreed = stringResource(R.string.assets_cache_cleared_bytes)
    val msgCleanNone = stringResource(R.string.clean_temp_none)

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                AssetsHomeTopBar(
                    isScanning = isScanning,
                    onRefresh = { scope.launch { inventoryRepo.refresh() } },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                if (isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                AssetsHomeStorageOverviewCard(
                    overview = snapshot.overview,
                    isLoaded = snapshot.isLoaded,
                    onQuickClean = {
                        scope.launch {
                            val freedTemp = inventoryRepo.cleanTempFiles()
                            val freedImg = inventoryRepo.clearAppImageCache()
                            val feedback = assetsHomeQuickCleanFeedback(freedTemp, freedImg)
                            val text = when (feedback) {
                                is AssetsHomeQuickCleanFeedback.Freed -> msgFreed.format(
                                    AssetInventoryRepository.formatBytes(feedback.bytes),
                                )

                                AssetsHomeQuickCleanFeedback.NothingToClean -> msgCleanNone
                            }
                            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )

                AssetsHomeTabRow(
                    selectedIndex = pagerState.currentPage,
                    onTabClick = { index ->
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                AssetsHomeTabPager(
                    pagerState = pagerState,
                    snapshot = snapshot,
                    downloadState = downloadState,
                    tagState = tagState,
                    presets = presets,
                    inventoryRepo = inventoryRepo,
                    tagRepo = tagRepo,
                    presetRepo = presetRepo,
                    onNavigateToModels = onNavigateToModels,
                    onOpenBackup = dialogState::openBackupDialog,
                    onPresetsChanged = { scope.launch { inventoryRepo.refresh() } },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        AssetsHomeDialogHost(
            showBackupDialog = dialogState.showBackupDialog,
            models = snapshot.models,
            onDismissBackup = {
                dialogState.dismissBackupDialog()
                scope.launch { inventoryRepo.refresh() }
            },
            onModelsChanged = { scope.launch { inventoryRepo.refresh() } },
        )
    }
}
