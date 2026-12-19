package io.github.xororz.localdream.ui.components.prompttag

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class PromptTagPopupGeometryTest {
    @Test
    fun resolveCaretLineTopPx_usesCursorRectWhenTextFitsField() {
        assertEquals(
            510f,
            resolveCaretLineTopPx(
                layoutHeightPx = 100,
                cursorTopInLayoutPx = 10f,
                innerHeightPx = 120f,
                innerTopPx = 500f,
                anchorTopPx = 480f,
            ),
            0.001f,
        )
        // Height within half a pixel counts as fitting.
        assertEquals(
            510f,
            resolveCaretLineTopPx(
                layoutHeightPx = 120,
                cursorTopInLayoutPx = 10f,
                innerHeightPx = 120f,
                innerTopPx = 500f,
                anchorTopPx = 480f,
            ),
            0.001f,
        )
    }

    @Test
    fun resolveCaretLineTopPx_fallsBackToAnchorWhenScrolledOrUnmeasured() {
        // Layout taller than the viewport: internally scrolled.
        assertEquals(
            480f,
            resolveCaretLineTopPx(
                layoutHeightPx = 400,
                cursorTopInLayoutPx = 10f,
                innerHeightPx = 120f,
                innerTopPx = 500f,
                anchorTopPx = 480f,
            ),
            0.001f,
        )
        // Inner height not measured yet.
        assertEquals(
            480f,
            resolveCaretLineTopPx(
                layoutHeightPx = 100,
                cursorTopInLayoutPx = 10f,
                innerHeightPx = 0f,
                innerTopPx = 500f,
                anchorTopPx = 480f,
            ),
            0.001f,
        )
        // No layout yet.
        assertEquals(
            480f,
            resolveCaretLineTopPx(
                layoutHeightPx = null,
                cursorTopInLayoutPx = null,
                innerHeightPx = 120f,
                innerTopPx = 500f,
                anchorTopPx = 480f,
            ),
            0.001f,
        )
    }

    @Test
    fun calculateCaretPopupPosition_placesAboveCaretLine() {
        val offset = calculateCaretPopupPosition(
            popupBottomPx = 1000,
            lineHeightPx = 40,
            safeTopPx = 50,
            bottomInsetPx = 0,
            anchorBounds = IntRect(20, 700, 420, 1000),
            windowSize = IntSize(1000, 2000),
            popupContentSize = IntSize(300, 200),
        )
        assertEquals(IntOffset(20, 800), offset)
    }

    @Test
    fun calculateCaretPopupPosition_clampsBottomAboveImeInset() {
        val offset = calculateCaretPopupPosition(
            popupBottomPx = 1500,
            lineHeightPx = 50,
            safeTopPx = 50,
            bottomInsetPx = 600,
            anchorBounds = IntRect(40, 1200, 440, 1500),
            windowSize = IntSize(1000, 2000),
            popupContentSize = IntSize(300, 200),
        )
        // visibleBottom = 1400; bottom = 1400 - 50 - 8 = 1342; aboveY = 1142.
        assertEquals(IntOffset(40, 1142), offset)
    }

    @Test
    fun calculateCaretPopupPosition_fallsBackBelowFieldWhenNoRoomAbove() {
        val offset = calculateCaretPopupPosition(
            popupBottomPx = 100,
            lineHeightPx = 40,
            safeTopPx = 80,
            bottomInsetPx = 0,
            anchorBounds = IntRect(30, 100, 400, 150),
            windowSize = IntSize(1000, 2000),
            popupContentSize = IntSize(300, 200),
        )
        // aboveY = 100 - 200 = -100 < 80; belowY = 150 + 8 = 158.
        assertEquals(IntOffset(30, 158), offset)
    }

    @Test
    fun calculateCaretPopupPosition_clampsToSafeTopWhenNeitherSideFits() {
        val offset = calculateCaretPopupPosition(
            popupBottomPx = 100,
            lineHeightPx = 40,
            safeTopPx = 80,
            bottomInsetPx = 0,
            anchorBounds = IntRect(30, 100, 400, 150),
            windowSize = IntSize(1000, 100),
            popupContentSize = IntSize(300, 200),
        )
        assertEquals(IntOffset(30, 80), offset)
    }

    @Test
    fun calculateCaretPopupPosition_clampsHorizontallyWithinWindow() {
        val windowSize = IntSize(1000, 2000)
        val popupSize = IntSize(300, 200)
        val left = calculateCaretPopupPosition(
            popupBottomPx = 1000,
            lineHeightPx = 40,
            safeTopPx = 0,
            bottomInsetPx = 0,
            anchorBounds = IntRect(-20, 700, 280, 1000),
            windowSize = windowSize,
            popupContentSize = popupSize,
        )
        assertEquals(IntOffset(0, 800), left)

        val right = calculateCaretPopupPosition(
            popupBottomPx = 1000,
            lineHeightPx = 40,
            safeTopPx = 0,
            bottomInsetPx = 0,
            anchorBounds = IntRect(950, 700, 1350, 1000),
            windowSize = windowSize,
            popupContentSize = popupSize,
        )
        // windowWidth - popupWidth = 700.
        assertEquals(IntOffset(700, 800), right)

        val widerThanWindow = calculateCaretPopupPosition(
            popupBottomPx = 1000,
            lineHeightPx = 40,
            safeTopPx = 0,
            bottomInsetPx = 0,
            anchorBounds = IntRect(500, 700, 1500, 1000),
            windowSize = IntSize(200, 2000),
            popupContentSize = popupSize,
        )
        assertEquals(IntOffset(0, 800), widerThanWindow)
    }
}
