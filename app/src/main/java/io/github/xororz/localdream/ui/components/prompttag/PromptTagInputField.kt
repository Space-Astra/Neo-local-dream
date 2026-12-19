package io.github.xororz.localdream.ui.components.prompttag

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation

// BasicTextField (instead of OutlinedTextField) so onTextLayout exposes the
// caret rectangle; the outlined look is reproduced with DecorationBox.
@Composable
internal fun PromptTagInputField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: @Composable (() -> Unit),
    enabled: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    textStyle: TextStyle,
    cursorBrush: Brush,
    outlinedColors: TextFieldColors,
    interactionSource: MutableInteractionSource,
    visualTransformation: VisualTransformation,
    maxCollapsedLines: Int,
    minCollapsedLines: Int,
    minExpandedLines: Int,
    onFocusChanged: (Boolean) -> Unit,
    onAnchorPositioned: (widthPx: Int, topPx: Float) -> Unit,
    onInnerPositioned: (topPx: Float, heightPx: Float) -> Unit,
    onTextLayout: (TextLayoutResult) -> Unit,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .onGloballyPositioned { coords ->
                onAnchorPositioned(coords.size.width, coords.positionInWindow().y)
            },
        enabled = enabled,
        textStyle = textStyle,
        visualTransformation = visualTransformation,
        maxLines = if (expanded) Int.MAX_VALUE else maxCollapsedLines,
        minLines = if (expanded) minExpandedLines else minCollapsedLines,
        interactionSource = interactionSource,
        cursorBrush = cursorBrush,
        onTextLayout = onTextLayout,
        decorationBox = { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = value.text,
                innerTextField = {
                    // Measure the inner text field so the caret's local rect can
                    // be converted into window coordinates.
                    Box(
                        modifier = Modifier.onGloballyPositioned { coords ->
                            onInnerPositioned(
                                coords.positionInWindow().y,
                                coords.size.height.toFloat(),
                            )
                        },
                    ) {
                        innerTextField()
                    }
                },
                enabled = enabled,
                singleLine = false,
                visualTransformation = visualTransformation,
                interactionSource = interactionSource,
                label = label,
                trailingIcon = {
                    IconButton(onClick = onToggleExpanded) {
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Default.KeyboardArrowUp
                            } else {
                                Icons.Default.KeyboardArrowDown
                            },
                            contentDescription = null,
                        )
                    }
                },
                colors = outlinedColors,
                container = {
                    OutlinedTextFieldDefaults.Container(
                        enabled = enabled,
                        isError = false,
                        interactionSource = interactionSource,
                        colors = outlinedColors,
                        shape = MaterialTheme.shapes.medium,
                    )
                },
            )
        },
    )
}
