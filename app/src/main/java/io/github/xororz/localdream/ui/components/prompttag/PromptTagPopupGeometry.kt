package io.github.xororz.localdream.ui.components.prompttag

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

internal const val CaretPopupGapPx = 8

// Window Y of the caret's line top. The popup bottom sits just above it, so
// it may cover the field's upper lines but never the line being typed.
// - When the text fits the field, the caret rect maps directly.
// - When the field is scrolled, the caret is kept on the last visible line,
//   so anchor to (viewport bottom - line height).
// - Before the first layout, fall back to the whole field's top.
internal fun resolveCaretLineTopPx(
    layoutHeightPx: Int?,
    cursorTopInLayoutPx: Float?,
    innerHeightPx: Float,
    innerTopPx: Float,
    anchorTopPx: Float,
): Float {
    if (layoutHeightPx != null && cursorTopInLayoutPx != null && innerHeightPx > 0f &&
        layoutHeightPx <= innerHeightPx + 0.5f
    ) {
        // Text fits the field (expanded grows to fit, or collapsed short
        // text): the caret rect maps directly to its on-screen line.
        return innerTopPx + cursorTopInLayoutPx
    }
    // Field is internally scrolled (collapsed long text) or not laid out
    // yet: the caret line cannot be derived reliably, so anchor above the
    // whole field. The field is only a couple of lines, so little is lost
    // and no line is ever covered, whichever one the caret is on.
    return anchorTopPx
}

internal fun calculateCaretPopupPosition(
    popupBottomPx: Int,
    lineHeightPx: Int,
    safeTopPx: Int,
    bottomInsetPx: Int,
    anchorBounds: IntRect,
    windowSize: IntSize,
    popupContentSize: IntSize,
): IntOffset {
    val gap = CaretPopupGapPx
    // Visible bottom is the lowest screen Y that is not occluded by the IME
    // or the navigation bar. Falling back to windowSize.height keeps the math
    // safe if insets are reported as 0 on some OEMs.
    val visibleBottom = (windowSize.height - bottomInsetPx).coerceAtLeast(0)

    // Place the popup so its bottom edge lands on popupBottomPx (just above the
    // caret line). When the IME pans the window up, the caret is lifted to just
    // above the keyboard but positionInWindow does not reflect the pan; the IME
    // inset does, so clamp the bottom to one line above the IME. That keeps the
    // popup above the (panned) caret line instead of covering it or spilling
    // onto the keyboard.
    val bottom = minOf(popupBottomPx, visibleBottom - lineHeightPx - gap)
    val aboveY = bottom - popupContentSize.height
    // Fall back below the field (read fresh from anchorBounds) when there is
    // not enough room above, e.g. the field is near the top of the window.
    val belowY = anchorBounds.bottom + gap

    val y = when {
        aboveY >= safeTopPx -> aboveY
        belowY + popupContentSize.height <= visibleBottom -> belowY
        else -> aboveY.coerceAtLeast(safeTopPx)
    }
    val x = anchorBounds.left.coerceIn(
        0,
        (windowSize.width - popupContentSize.width).coerceAtLeast(0),
    )
    return IntOffset(x, y)
}
