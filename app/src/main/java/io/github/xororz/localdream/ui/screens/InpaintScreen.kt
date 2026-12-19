package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.inpaint.INPAINT_DEFAULT_BRUSH_COLOR
import io.github.xororz.localdream.ui.screens.inpaint.InpaintEditorStateHolder
import io.github.xororz.localdream.ui.screens.inpaint.InpaintEditorsCanvas
import io.github.xororz.localdream.ui.screens.inpaint.InpaintEditorsControls
import io.github.xororz.localdream.ui.screens.inpaint.InpaintEditorsDialogs
import io.github.xororz.localdream.ui.screens.inpaint.InpaintEditorsOverlays
import io.github.xororz.localdream.ui.screens.inpaint.InpaintMaskCompositor
import io.github.xororz.localdream.ui.screens.inpaint.InpaintTopBar
import io.github.xororz.localdream.ui.screens.inpaint.toolModeFromName

enum class ToolMode {
    BRUSH,
    ERASER,
}

data class PathData(val points: List<Offset>, val size: Float, val mode: ToolMode, val color: Int = Color.WHITE)

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun InpaintScreen(
    originalBitmap: Bitmap,
    existingMaskBitmap: Bitmap? = null,
    existingPathHistory: List<PathData>? = null,
    existingMaskInverted: Boolean = false,
    onInpaintComplete: (String, Bitmap, Bitmap, List<PathData>, Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current

    val msgErrorWithDetail = stringResource(R.string.error_with_detail)
    val msgUnknownError = stringResource(R.string.unknown_error)

    val sharedPrefs =
        remember { context.getSharedPreferences("inpaint_prefs", Context.MODE_PRIVATE) }
    val savedColor = remember { sharedPrefs.getInt("brush_color", INPAINT_DEFAULT_BRUSH_COLOR) }
    val savedToolModeName = remember { sharedPrefs.getString("tool_mode", ToolMode.BRUSH.name) }

    val currentOnInpaintComplete by rememberUpdatedState(onInpaintComplete)
    val compositor = remember(originalBitmap) {
        InpaintMaskCompositor(
            originalBitmap = originalBitmap,
            existingMaskBitmap = existingMaskBitmap,
        )
    }
    val editor = remember(originalBitmap) {
        InpaintEditorStateHolder(
            scope = coroutineScope,
            encodeMask = compositor::encodeMask,
            onExportReady = { base64String, snapshot ->
                currentOnInpaintComplete(
                    base64String,
                    originalBitmap,
                    compositor.maskBitmap,
                    snapshot.paths,
                    snapshot.maskInverted,
                )
            },
            errorMessageFor = { error ->
                msgErrorWithDetail.format(error.message ?: msgUnknownError)
            },
            imageWidth = originalBitmap.width,
            imageHeight = originalBitmap.height,
            screenDensity = density.density,
            initialBrushColor = savedColor,
            initialToolMode = toolModeFromName(savedToolModeName),
            existingPathHistory = existingPathHistory,
            initialMaskInverted = existingMaskInverted,
        )
    }

    val originalImageBitmap = remember(originalBitmap) { originalBitmap.asImageBitmap() }

    LaunchedEffect(editor.currentToolMode) {
        sharedPrefs.edit { putString("tool_mode", editor.currentToolMode.name) }
    }
    LaunchedEffect(editor.brushColor) {
        sharedPrefs.edit { putInt("brush_color", editor.brushColor) }
    }
    LaunchedEffect(editor.maskRevision) {
        compositor.rebuild(paths = editor.pathHistory, maskInverted = editor.maskInverted)
    }

    BackHandler { onCancel() }

    InpaintEditorsDialogs(editor)

    Scaffold(
        topBar = {
            InpaintTopBar(
                confirmEnabled = editor.confirmEnabled,
                onBack = onCancel,
                onConfirm = { editor.submitExport() },
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                InpaintEditorsCanvas(
                    holder = editor,
                    originalImageBitmap = originalImageBitmap,
                    committedMaskImage = compositor.committedMaskImage,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clipToBounds(),
                )
                InpaintEditorsControls(editor)
            }

            InpaintEditorsOverlays(editor)
        }
    }
}
