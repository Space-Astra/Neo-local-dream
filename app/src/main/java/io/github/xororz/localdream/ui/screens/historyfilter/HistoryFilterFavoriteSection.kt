package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.FavoriteFilter

@Composable
internal fun HistoryFilterFavoriteSection(
    selectedFavorites: Set<FavoriteFilter>?,
    onToggleFavorite: (FavoriteFilter) -> Unit,
) {
    Section(stringResource(R.string.history_filter_favorites)) {
        ChipRow {
            val favoriteOptions = listOf(
                FavoriteFilter.FAVORITE to
                    stringResource(R.string.history_filter_favorite),
                FavoriteFilter.NOT_FAVORITE to
                    stringResource(R.string.history_filter_not_favorite),
            )
            favoriteOptions.forEach { (option, label) ->
                ToneFilterChip(
                    selected = selectedFavorites?.contains(option) == true,
                    onClick = { onToggleFavorite(option) },
                    label = { Text(label) },
                )
            }
        }
    }
}
