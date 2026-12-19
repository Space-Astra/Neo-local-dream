package io.github.xororz.localdream.ui.components.prompttag

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.xororz.localdream.data.TagSuggestion
import kotlin.math.roundToInt

@Composable
internal fun PromptTagSuggestionPopup(
    value: TextFieldValue,
    suggestions: List<TagSuggestion>,
    highlightQuery: String?,
    onSuggestionClick: (TagSuggestion) -> Unit,
    onDismissSuggestions: () -> Unit,
    anchorWidthPx: Int,
    anchorTopPx: Float,
    textLayout: TextLayoutResult?,
    innerTopPx: Float,
    innerHeightPx: Float,
    inputTextStyle: TextStyle,
    onAddTag: () -> Unit,
    onClearTag: () -> Unit,
    onIncreaseWeight: () -> Unit,
    onDecreaseWeight: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    undoEnabled: Boolean,
    redoEnabled: Boolean,
) {
    // Back gesture closes the suggestion popup. The Popup itself is not
    // focusable (so it never steals IME focus), so dismissOnBackPress never
    // fires; this BackHandler is what actually catches the gesture.
    BackHandler(enabled = true) { onDismissSuggestions() }

    // Reset the scroll to the top whenever the suggestion list changes. This
    // has to fire after the new list is applied: LazyColumn keyed items keep
    // the previously-anchored row pinned, so a freshly promoted top match
    // (e.g. "underwater" overtaking "underwear") would otherwise stay scrolled
    // off the top of the viewport.
    val listState = rememberLazyListState()
    LaunchedEffect(suggestions) {
        listState.scrollToItem(0)
    }

    val density = LocalDensity.current
    val widthDp = with(density) { anchorWidthPx.toDp() }
    val gapDp = 8.dp
    val gapPx = with(density) { gapDp.toPx() }

    // Insets observed live so the popup tracks IME open/close animations.
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val statusTopPx = WindowInsets.statusBars.getTop(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val bottomInsetPx = maxOf(imeBottomPx, navBottomPx)

    val caretLineTopPx = run {
        val layout = textLayout
        val cursorOffset = layout?.let { value.selection.start.coerceIn(0, it.layoutInput.text.length) }
        val cursorTopInLayoutPx = if (layout != null && cursorOffset != null) {
            layout.getCursorRect(cursorOffset).top
        } else {
            null
        }
        resolveCaretLineTopPx(
            layoutHeightPx = layout?.size?.height,
            cursorTopInLayoutPx = cursorTopInLayoutPx,
            innerHeightPx = innerHeightPx,
            innerTopPx = innerTopPx,
            anchorTopPx = anchorTopPx,
        )
    }
    val popupBottomPx = (caretLineTopPx - gapPx).roundToInt()

    // One text line, used to keep the popup above the caret even when the IME
    // pans the window up: positionInWindow does not reflect a pan, but the IME
    // inset does, so the provider clamps the popup to one line above the IME.
    val lineHeightPx = run {
        val layout = textLayout
        if (layout != null && layout.lineCount > 0) {
            layout.getLineBottom(0) - layout.getLineTop(0)
        } else {
            with(density) {
                val lh = inputTextStyle.lineHeight
                if (lh.isSp) lh.toPx() else 24.sp.toPx()
            }
        }
    }.roundToInt()

    // Space above the caret line that is visible (excludes the status bar). The
    // toolbar and divider are fixed chrome below the list, so the list cap is
    // that budget minus the chrome.
    val availableAbovePx = (caretLineTopPx - statusTopPx - gapPx).coerceAtLeast(0f)
    val capDp = with(density) { minOf(280.dp, availableAbovePx.toDp()) }
    val maxHeightDp = (capDp - PromptTagToolbarHeight - 1.dp).coerceAtLeast(0.dp)
    Popup(
        // Bottom-anchored to the caret line. popupBottomPx only changes when the
        // caret moves to another line, so during same-line typing and list
        // resizes the provider instance is stable and nothing jumps.
        popupPositionProvider = remember(popupBottomPx, lineHeightPx, statusTopPx, bottomInsetPx) {
            CaretAnchorPositionProvider(
                popupBottomPx = popupBottomPx,
                lineHeightPx = lineHeightPx,
                safeTopPx = statusTopPx,
                bottomInsetPx = bottomInsetPx,
            )
        },
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        // Fixed-size box spanning the whole reserved region, so the popup
        // window never resizes as the list grows/shrinks (that resize is what
        // made it jump). The card is bottom-aligned, hugging the caret line;
        // the list grows upward inside, with transparent space above.
        Box(
            modifier = Modifier
                .width(widthDp)
                .height(capDp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Card(
                modifier = Modifier.width(widthDp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            ) {
                if (suggestions.isNotEmpty()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxHeightDp),
                    ) {
                        items(
                            items = suggestions,
                            key = { it.replacementTag },
                        ) { suggestion ->
                            SuggestionRow(
                                suggestion = suggestion,
                                highlightQuery = highlightQuery,
                                onClick = { onSuggestionClick(suggestion) },
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                // Action row at the bottom of the card, right above the caret,
                // so it keeps a stable position no matter how the suggestion
                // list above it resizes.
                TagActionToolbar(
                    onAddTag = onAddTag,
                    onClearTag = onClearTag,
                    onIncreaseWeight = onIncreaseWeight,
                    onDecreaseWeight = onDecreaseWeight,
                    onUndo = onUndo,
                    onRedo = onRedo,
                    onClose = onDismissSuggestions,
                    undoEnabled = undoEnabled,
                    redoEnabled = redoEnabled,
                )
            }
        }
    }
}

private class CaretAnchorPositionProvider(
    private val popupBottomPx: Int,
    private val lineHeightPx: Int,
    private val safeTopPx: Int,
    private val bottomInsetPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = calculateCaretPopupPosition(
        popupBottomPx = popupBottomPx,
        lineHeightPx = lineHeightPx,
        safeTopPx = safeTopPx,
        bottomInsetPx = bottomInsetPx,
        anchorBounds = anchorBounds,
        windowSize = windowSize,
        popupContentSize = popupContentSize,
    )
}
