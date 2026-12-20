package io.github.xororz.localdream.ui.screens.models

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.ui.theme.Motion

/** Animated row of dots indicating the selected model-list page. */
@Composable
internal fun ModelListTabPageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        repeat(pageCount) { index ->
            val isSelected = currentPage == index
            val sizeFloat by animateFloatAsState(
                targetValue = if (isSelected) 10f else 8f,
                animationSpec = Motion.springExpressiveSpatial(),
                label = "IndicatorSize",
            )
            val color by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                animationSpec = tween(Motion.DurationMedium),
                label = "IndicatorColor",
            )
            Box(
                modifier = Modifier
                    .size(sizeFloat.dp)
                    .background(
                        color = color,
                        shape = CircleShape,
                    ),
            )
        }
    }
}
