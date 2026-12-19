package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.xororz.localdream.ui.theme.Motion

/** Tappable result preview with a static shadowed surface and crossfaded image. */
@Composable
internal fun RunPageResultPreview(
    currentBitmap: Bitmap?,
    imageVersion: Int,
    onPreviewClick: () -> Unit,
) {
    // The shadowed Surface stays outside AnimatedContent: a
    // drop shadow rendered inside the crossfade's alpha layer
    // composites with a rectangular outline and flashes square
    // corners. Keeping it static lets only the image crossfade,
    // clipped to the rounded shape.
    Surface(
        onClick = onPreviewClick,
        enabled = currentBitmap != null,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = MaterialTheme.shapes.medium,
        shadowElevation = 4.dp,
    ) {
        AnimatedContent(
            targetState = imageVersion to currentBitmap,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                fadeIn(animationSpec = Motion.Fade) togetherWith
                    fadeOut(animationSpec = Motion.FadeOut)
            },
            label = "ImagePreviewCrossfade",
        ) { (_, bitmap) ->
            val context = LocalContext.current
            bitmap?.let {
                val previewRequest = remember(it) {
                    ImageRequest.Builder(context)
                        .data(it)
                        .size(coil.size.Size.ORIGINAL)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = previewRequest,
                    contentDescription = "generated image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
