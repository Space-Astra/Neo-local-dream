package io.github.xororz.localdream.ui.components.prompttag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

// Fixed height of the pinned action toolbar, subtracted from the suggestion
// list's height budget so the list never pushes the toolbar off the region.
internal val PromptTagToolbarHeight = 48.dp

@Composable
internal fun TagActionToolbar(
    onAddTag: () -> Unit,
    onClearTag: () -> Unit,
    onIncreaseWeight: () -> Unit,
    onDecreaseWeight: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClose: () -> Unit,
    undoEnabled: Boolean,
    redoEnabled: Boolean,
) {
    // Tonal groups read apart at a glance: tag edits (secondary), weight steps
    // (tertiary), undo/redo history (primary) and a neutral close. This mirrors
    // the MD3 Expressive button-group look without depending on experimental APIs.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PromptTagToolbarHeight)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarAction(
            icon = Icons.Default.Add,
            contentDescription = "add tag",
            container = MaterialTheme.colorScheme.secondaryContainer,
            onColor = MaterialTheme.colorScheme.onSecondaryContainer,
            onClick = onAddTag,
        )
        ToolbarAction(
            icon = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = "clear tag",
            container = MaterialTheme.colorScheme.secondaryContainer,
            onColor = MaterialTheme.colorScheme.onSecondaryContainer,
            onClick = onClearTag,
        )
        ToolbarAction(
            icon = Icons.Default.ArrowUpward,
            contentDescription = "increase weight",
            container = MaterialTheme.colorScheme.tertiaryContainer,
            onColor = MaterialTheme.colorScheme.onTertiaryContainer,
            onClick = onIncreaseWeight,
        )
        ToolbarAction(
            icon = Icons.Default.ArrowDownward,
            contentDescription = "decrease weight",
            container = MaterialTheme.colorScheme.tertiaryContainer,
            onColor = MaterialTheme.colorScheme.onTertiaryContainer,
            onClick = onDecreaseWeight,
        )
        ToolbarAction(
            icon = Icons.AutoMirrored.Filled.Undo,
            contentDescription = "undo",
            container = MaterialTheme.colorScheme.primaryContainer,
            onColor = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = onUndo,
            enabled = undoEnabled,
        )
        ToolbarAction(
            icon = Icons.AutoMirrored.Filled.Redo,
            contentDescription = "redo",
            container = MaterialTheme.colorScheme.primaryContainer,
            onColor = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = onRedo,
            enabled = redoEnabled,
        )
        ToolbarAction(
            icon = Icons.Default.Close,
            contentDescription = "close suggestions",
            container = MaterialTheme.colorScheme.surfaceVariant,
            onColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onClose,
        )
    }
}

@Composable
private fun RowScope.ToolbarAction(
    icon: ImageVector,
    contentDescription: String,
    container: Color,
    onColor: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val disabledAlpha = 0.38f
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(vertical = 6.dp),
        shape = MaterialTheme.shapes.large,
        color = if (enabled) container else container.copy(alpha = disabledAlpha),
        contentColor = if (enabled) onColor else onColor.copy(alpha = disabledAlpha),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
