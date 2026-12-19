package io.github.xororz.localdream.ui.screens.models

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

private val UrlPattern = Regex("https://[^\\s,，、。]+")

@Composable
internal fun CustomModelHintLinkText(hintText: String) {
    val linkColor = MaterialTheme.colorScheme.primary
    val hintAnnotated = buildAnnotatedString {
        var lastIndex = 0
        for (match in UrlPattern.findAll(hintText)) {
            append(hintText.substring(lastIndex, match.range.first))
            withLink(
                LinkAnnotation.Url(
                    url = match.value,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline,
                        ),
                    ),
                ),
            ) {
                append(match.value)
            }
            lastIndex = match.range.last + 1
        }
        append(hintText.substring(lastIndex))
    }
    Text(
        text = hintAnnotated,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun CustomModelNameField(
    modelName: String,
    onModelNameChange: (String) -> Unit,
    isIdReserved: Boolean,
) {
    OutlinedTextField(
        value = modelName,
        onValueChange = onModelNameChange,
        label = { Text(stringResource(R.string.custom_model_name)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(stringResource(R.string.custom_model_name_hint)) },
        isError = isIdReserved,
        supportingText = if (isIdReserved) {
            { Text(stringResource(R.string.custom_model_id_reserved)) }
        } else {
            null
        },
    )
}

@Composable
internal fun CustomFilledPickerButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    FilledTonalButton(onClick = onClick, modifier = modifier) {
        CustomPickerButtonContent(icon = icon, text = text)
    }
}

@Composable
internal fun CustomOutlinedPickerButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        CustomPickerButtonContent(icon = icon, text = text)
    }
}

@Composable
private fun CustomPickerButtonContent(icon: ImageVector, text: String) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(text = text)
}

@Composable
internal fun CustomSelectedFileLabel(fileName: String) {
    Text(
        text = "Selected: $fileName",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun CustomNpuModelDialogContent(
    modelName: String,
    onModelNameChange: (String) -> Unit,
    isIdReserved: Boolean,
    selectedZipFileName: String?,
    onPickZip: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CustomModelHintLinkText(stringResource(R.string.custom_npu_model_hint))
        CustomModelNameField(
            modelName = modelName,
            onModelNameChange = onModelNameChange,
            isIdReserved = isIdReserved,
        )
        CustomFilledPickerButton(
            icon = Icons.Default.Folder,
            text = selectedZipFileName?.let { stringResource(R.string.zip_file_selected) }
                ?: stringResource(R.string.select_zip_file),
            onClick = onPickZip,
        )
        selectedZipFileName?.let { fileName ->
            CustomSelectedFileLabel(fileName = fileName)
        }
    }
}
