package io.github.xororz.localdream.ui.screens.assets

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.StorageOverview
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.ui.screens.DataBackupDialog
import io.github.xororz.localdream.ui.screens.ModelStorageMoveOverlay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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

    var showBackupDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        inventoryRepo.ensureLoaded()
    }

    LaunchedEffect(downloadState) {
        if (downloadState is ModelDownloadService.DownloadState.Success) {
            inventoryRepo.refresh()
        }
    }

    val tabTitles = listOf(
        stringResource(R.string.assets_tab_models),
        stringResource(R.string.assets_tab_downloads),
        stringResource(R.string.assets_tab_upscalers),
        stringResource(R.string.assets_tab_addons),
        stringResource(R.string.assets_tab_presets),
        stringResource(R.string.assets_tab_storage),
    )
    val pagerState = rememberPagerState(pageCount = { tabTitles.size })
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val msgFreed = stringResource(R.string.assets_cache_cleared_bytes)
    val msgCleanNone = stringResource(R.string.clean_temp_none)

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.assets_title)) },
                    actions = {
                        IconButton(
                            onClick = { scope.launch { inventoryRepo.refresh() } },
                            enabled = !isScanning,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.assets_rescan),
                            )
                        }
                    },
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

                StorageOverviewCard(
                    overview = snapshot.overview,
                    isLoaded = snapshot.isLoaded,
                    onQuickClean = {
                        scope.launch {
                            val freedTemp = inventoryRepo.cleanTempFiles()
                            val freedImg = inventoryRepo.clearAppImageCache()
                            val totalFreed = freedTemp + freedImg
                            val text = if (totalFreed > 0L) {
                                msgFreed.format(AssetInventoryRepository.formatBytes(totalFreed))
                            } else {
                                msgCleanNone
                            }
                            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )

                PrimaryScrollableTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    edgePadding = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    tabTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            },
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f),
                ) { page ->
                    when (page) {
                        0 -> AssetModelsTab(
                            models = snapshot.models,
                            inventoryRepo = inventoryRepo,
                        )

                        1 -> AssetDownloadsTab(
                            downloadState = downloadState,
                            onBrowseModels = onNavigateToModels,
                        )

                        2 -> AssetUpscalersTab(
                            upscalers = snapshot.upscalers,
                            downloadState = downloadState,
                            inventoryRepo = inventoryRepo,
                        )

                        3 -> AssetAddonsTab(
                            embeddings = snapshot.embeddings,
                            loras = snapshot.loras,
                            inventoryRepo = inventoryRepo,
                        )

                        4 -> AssetDictionariesAndPresetsTab(
                            tagState = tagState,
                            tagRepo = tagRepo,
                            presets = presets,
                            presetRepo = presetRepo,
                            onChanged = { scope.launch { inventoryRepo.refresh() } },
                        )

                        else -> AssetStorageAndCacheTab(
                            overview = snapshot.overview,
                            inventoryRepo = inventoryRepo,
                            onOpenBackup = { showBackupDialog = true },
                        )
                    }
                }
            }
        }

        if (showBackupDialog) {
            DataBackupDialog(
                installedModelIds = snapshot.models.map { it.id }.toSet(),
                onDismiss = {
                    showBackupDialog = false
                    scope.launch { inventoryRepo.refresh() }
                },
            )
        }

        ModelStorageMoveOverlay(
            onModelsChanged = {
                scope.launch { inventoryRepo.refresh() }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageOverviewCard(
    overview: StorageOverview,
    isLoaded: Boolean,
    onQuickClean: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val modelsColor = MaterialTheme.colorScheme.primary
    val upscalersColor = MaterialTheme.colorScheme.tertiary
    val historyColor = MaterialTheme.colorScheme.secondary
    val addonsColor = Color(0xFF43A047)
    val cachesColor = MaterialTheme.colorScheme.error

    val addonsTotal = overview.embeddingsBytes + overview.lorasBytes + overview.tagDictBytes
    val cachesTotal = overview.modelCacheBytes + overview.appCacheBytes + overview.cleanableTempBytes
    val totalBarBytes = (
        overview.modelsBytes +
            overview.upscalersBytes +
            overview.historyBytes +
            addonsTotal +
            cachesTotal
        ).coerceAtLeast(1L)

    val segments = listOf(
        Triple(stringResource(R.string.assets_storage_models_label), overview.modelsBytes, modelsColor),
        Triple(stringResource(R.string.assets_storage_upscalers_label), overview.upscalersBytes, upscalersColor),
        Triple(stringResource(R.string.assets_storage_history_label), overview.historyBytes, historyColor),
        Triple(stringResource(R.string.assets_storage_addons_label), addonsTotal, addonsColor),
        Triple(stringResource(R.string.assets_storage_caches_label), cachesTotal, cachesColor),
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(
                                R.string.assets_storage_total_managed,
                                if (isLoaded) AssetInventoryRepository.formatBytes(overview.totalManagedBytes) else "…",
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val locLabel = when (overview.location) {
                            ModelStorage.Location.INTERNAL -> stringResource(R.string.model_storage_internal)

                            ModelStorage.Location.DOWNLOADS -> stringResource(
                                R.string.model_storage_public,
                                ModelStorage.PUBLIC_FOLDER,
                            )
                        }
                        Text(
                            text = "$locLabel · " + stringResource(
                                R.string.assets_storage_free,
                                if (isLoaded) AssetInventoryRepository.formatBytes(overview.freeBytes) else "…",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isLoaded && overview.savedByDedupBytes > 0L) {
                            Text(
                                text = stringResource(
                                    R.string.assets_storage_saved_by_dedup,
                                    AssetInventoryRepository.formatBytes(overview.savedByDedupBytes),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                FilledTonalButton(
                    onClick = onQuickClean,
                    enabled = isLoaded && (overview.cleanableTempBytes + overview.appCacheBytes) > 0L,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CleaningServices,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.assets_quick_clean),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                segments.forEach { (_, bytes, color) ->
                    val fraction = (bytes.toFloat() / totalBarBytes.toFloat()).coerceIn(0f, 1f)
                    if (fraction > 0.008f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(fraction)
                                .background(color),
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                segments.forEach { (label, bytes, color) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                        Text(
                            text = "$label ${AssetInventoryRepository.formatBytes(bytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
