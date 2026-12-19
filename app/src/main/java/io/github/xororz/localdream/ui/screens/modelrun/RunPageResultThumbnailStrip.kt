package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.xororz.localdream.data.HistoryItem

/** Recent thumbnails below the preview; snaps back to the head when a new result arrives. */
@Composable
internal fun RunPageResultThumbnailStrip(
    recentHistory: List<HistoryItem>,
    onHistoryThumbClick: (HistoryItem) -> Unit,
) {
    if (shouldShowResultThumbnailStrip(recentHistory.size)) {
        val thumbListState = rememberLazyListState()
        val newestId = recentHistory.firstOrNull()?.id
        LaunchedEffect(newestId) {
            // New items are inserted at the head and the keyed lazy list anchors
            // to the currently visible thumb; the snap is ordered after the
            // anchoring measure pass via the frame wait.
            if (
                shouldSnapThumbStripToNewest(
                    newestId = newestId,
                    firstVisibleItemIndex = thumbListState.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = thumbListState.firstVisibleItemScrollOffset,
                )
            ) {
                withFrameNanos {}
                thumbListState.scrollToItem(0)
            }
        }
        LazyRow(
            state = thumbListState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(
                8.dp,
            ),
        ) {
            items(
                recentHistory.take(RESULT_THUMBNAIL_LIMIT),
                key = { it.id },
            ) { item ->
                val context = LocalContext.current
                val thumbRequest = remember(item.imageFile.path) {
                    ImageRequest.Builder(context)
                        .data(item.imageFile)
                        .size(256)
                        .crossfade(true)
                        .build()
                }
                Card(
                    onClick = { onHistoryThumbClick(item) },
                    modifier = Modifier.size(72.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = "thumb",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
