package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.assets.AssetInventoryRepository

/** Health state rendered by the model asset status badge. */
enum class ModelAssetHealth { HEALTHY, INCOMPLETE }

fun modelAssetHealth(isHealthy: Boolean): ModelAssetHealth = if (isHealthy) ModelAssetHealth.HEALTHY else ModelAssetHealth.INCOMPLETE

fun modelAssetSummary(backendLabel: String, totalBytes: Long): String = "$backendLabel · ${AssetInventoryRepository.formatBytes(totalBytes)}"

fun modelAssetHasCache(cacheBytes: Long): Boolean = cacheBytes > 0L

fun modelAssetPatchSummary(patchResolutions: List<Resolution>): String? = patchResolutions.takeIf { it.isNotEmpty() }?.joinToString { it.toString() }

fun modelAssetDetailSubtitle(id: String, backendLabel: String): String = "ID: $id · $backendLabel"

fun modelCacheClearLabel(title: String, cacheBytes: Long): String = "$title (${AssetInventoryRepository.formatBytes(cacheBytes)})"
