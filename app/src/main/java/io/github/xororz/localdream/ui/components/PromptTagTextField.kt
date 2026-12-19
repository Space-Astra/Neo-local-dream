package io.github.xororz.localdream.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import io.github.xororz.localdream.data.TagSuggestion
import io.github.xororz.localdream.ui.components.prompttag.PromptTagInputField
import io.github.xororz.localdream.ui.components.prompttag.PromptTagSuggestionPopup
import io.github.xororz.localdream.ui.components.prompttag.overflowVisualTransformation

@Composable
fun PromptTagTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: @Composable (() -> Unit),
    suggestions: List<TagSuggestion>,
    onSuggestionClick: (TagSuggestion) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showSuggestions: Boolean = true,
    onFocusChanged: (Boolean) -> Unit = {},
    onDismissSuggestions: () -> Unit = {},
    showToolbar: Boolean = false,
    onAddTag: () -> Unit = {},
    onClearTag: () -> Unit = {},
    onIncreaseWeight: () -> Unit = {},
    onDecreaseWeight: () -> Unit = {},
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    undoEnabled: Boolean = false,
    redoEnabled: Boolean = false,
    highlightQuery: String? = null,
    overflowOffset: Int = -1,
    maxCollapsedLines: Int = 2,
    minCollapsedLines: Int = 2,
    minExpandedLines: Int = 3,
) {
    var expanded by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    var anchorTopPx by remember { mutableFloatStateOf(0f) }
    // Caret tracking: the text layout plus the inner text field's window position
    // and height let us locate the exact pixel line of the caret, so the popup can
    // sit just above the line being typed rather than above the whole (tall) field.
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var innerTopPx by remember { mutableFloatStateOf(0f) }
    var innerHeightPx by remember { mutableFloatStateOf(0f) }
    val interactionSource = remember { MutableInteractionSource() }
    val outlinedColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    )
    val inputTextStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
    )
    val cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)

    // Grey out the portion of the prompt past the CLIP token limit. The offset
    // is a UTF-16 index from the backend; it may lag the latest keystroke, so
    // the transformation clamps it to the current text length.
    val overflowColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    val overflowTransformation = remember(overflowOffset, overflowColor) {
        overflowVisualTransformation(overflowOffset, overflowColor)
    }

    Column(modifier = modifier) {
        // BasicTextField (instead of OutlinedTextField) so onTextLayout exposes the
        // caret rectangle; the outlined look is reproduced with DecorationBox.
        PromptTagInputField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            enabled = enabled,
            expanded = expanded,
            onToggleExpanded = { expanded = !expanded },
            textStyle = inputTextStyle,
            cursorBrush = cursorBrush,
            outlinedColors = outlinedColors,
            interactionSource = interactionSource,
            visualTransformation = overflowTransformation,
            maxCollapsedLines = maxCollapsedLines,
            minCollapsedLines = minCollapsedLines,
            minExpandedLines = minExpandedLines,
            onFocusChanged = onFocusChanged,
            onAnchorPositioned = { widthPx, topPx ->
                anchorWidthPx = widthPx
                anchorTopPx = topPx
            },
            onInnerPositioned = { topPx, heightPx ->
                innerTopPx = topPx
                innerHeightPx = heightPx
            },
            onTextLayout = { textLayout = it },
        )

        // The popup stays up for the toolbar even once the dictionary has no matches
        // (e.g. right after a completion is applied, or after a weight is wrapped),
        // so it does not blink away between edits. It lives inside this Column (not
        // as a sibling) so the zero-size popup node does not add an extra gap under
        // the parent's spacedBy arrangement, which pushed the next field down.
        if (showSuggestions && (suggestions.isNotEmpty() || showToolbar) && anchorWidthPx > 0) {
            PromptTagSuggestionPopup(
                value = value,
                suggestions = suggestions,
                highlightQuery = highlightQuery,
                onSuggestionClick = onSuggestionClick,
                onDismissSuggestions = onDismissSuggestions,
                anchorWidthPx = anchorWidthPx,
                anchorTopPx = anchorTopPx,
                textLayout = textLayout,
                innerTopPx = innerTopPx,
                innerHeightPx = innerHeightPx,
                inputTextStyle = inputTextStyle,
                onAddTag = onAddTag,
                onClearTag = onClearTag,
                onIncreaseWeight = onIncreaseWeight,
                onDecreaseWeight = onDecreaseWeight,
                onUndo = onUndo,
                onRedo = onRedo,
                undoEnabled = undoEnabled,
                redoEnabled = redoEnabled,
            )
        }
    }
}
