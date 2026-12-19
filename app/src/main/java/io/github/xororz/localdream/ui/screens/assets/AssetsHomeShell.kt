package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.AssetInventorySnapshot
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.service.ModelDownloadService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssetsHomeTopBar(
    isScanning: Boolean,
    onRefresh: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
) {
    TopAppBar(
        modifier = modifier,
        title = { Text(stringResource(R.string.assets_title)) },
        actions = {
            IconButton(
                onClick = onRefresh,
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
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AssetsHomeTabRow(
    selectedIndex: Int,
    onTabClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    PrimaryScrollableTabRow(
        selectedTabIndex = selectedIndex,
        edgePadding = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        assetsHomeTabs.forEachIndexed { index, tab ->
            Tab(
                selected = selectedIndex == index,
                onClick = { onTabClick(index) },
                text = {
                    Text(
                        text = stringResource(assetsHomeTabTitleRes(tab)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                },
            )
        }
    }
}

@Composable
internal fun AssetsHomeTabPager(
    pagerState: PagerState,
    snapshot: AssetInventorySnapshot,
    downloadState: ModelDownloadService.DownloadState,
    tagState: DictionaryState,
    presets: List<GenerationPresetEntity>,
    inventoryRepo: AssetInventoryRepository,
    tagRepo: TagAutocompleteRepository,
    presetRepo: PresetRepository,
    onNavigateToModels: () -> Unit,
    onOpenBackup: () -> Unit,
    onPresetsChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(
        state = pagerState,
        modifier = modifier,
    ) { page ->
        when (assetsHomeTabAt(page)) {
            AssetsHomeTab.MODELS -> AssetModelsTab(
                models = snapshot.models,
                inventoryRepo = inventoryRepo,
            )

            AssetsHomeTab.DOWNLOADS -> AssetDownloadsTab(
                downloadState = downloadState,
                onBrowseModels = onNavigateToModels,
            )

            AssetsHomeTab.UPSCALERS -> AssetUpscalersTab(
                upscalers = snapshot.upscalers,
                downloadState = downloadState,
                inventoryRepo = inventoryRepo,
            )

            AssetsHomeTab.ADDONS -> AssetAddonsTab(
                embeddings = snapshot.embeddings,
                loras = snapshot.loras,
                inventoryRepo = inventoryRepo,
            )

            AssetsHomeTab.PRESETS -> AssetDictionariesAndPresetsTab(
                tagState = tagState,
                tagRepo = tagRepo,
                presets = presets,
                presetRepo = presetRepo,
                onChanged = onPresetsChanged,
            )

            AssetsHomeTab.STORAGE -> AssetStorageAndCacheTab(
                overview = snapshot.overview,
                inventoryRepo = inventoryRepo,
                onOpenBackup = onOpenBackup,
            )
        }
    }
}

private fun assetsHomeTabTitleRes(tab: AssetsHomeTab): Int = when (tab) {
    AssetsHomeTab.MODELS -> R.string.assets_tab_models
    AssetsHomeTab.DOWNLOADS -> R.string.assets_tab_downloads
    AssetsHomeTab.UPSCALERS -> R.string.assets_tab_upscalers
    AssetsHomeTab.ADDONS -> R.string.assets_tab_addons
    AssetsHomeTab.PRESETS -> R.string.assets_tab_presets
    AssetsHomeTab.STORAGE -> R.string.assets_tab_storage
}
