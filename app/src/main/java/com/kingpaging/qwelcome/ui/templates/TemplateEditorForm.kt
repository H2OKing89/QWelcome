@file:OptIn(ExperimentalMaterial3Api::class)

package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.ui.components.InteractivePlaceholderChip
import com.kingpaging.qwelcome.ui.components.NeonOutlinedField

internal const val TEMPLATE_VARIABLE_TOOLBAR_TEST_TAG = "template_variable_toolbar"

@Composable
internal fun TemplateNameField(
    name: String,
    nameError: Int?,
    focusRequester: FocusRequester,
    onNameChange: (String) -> Unit,
    onNext: () -> Unit,
) {
    NeonOutlinedField(
        value = name,
        onValueChange = onNameChange,
        label = { Text(stringResource(R.string.label_name)) },
        accentColor = MaterialTheme.colorScheme.primary,
        errorText = nameError?.let { stringResource(it) },
        singleLine = true,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        keyboardActions = KeyboardActions(onNext = { onNext() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
    )
}

@Suppress("FunctionNaming")
@Composable
internal fun PlaceholderToolbar(onInsertPlaceholder: (String) -> Unit) {
    LazyRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(TEMPLATE_VARIABLE_TOOLBAR_TEST_TAG),
        contentPadding = PaddingValues(end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "insert_label") {
            Text(
                text = stringResource(R.string.label_insert),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(
            items = MessageTemplate.PLACEHOLDERS,
            key = { it.first },
        ) { (placeholder, _) ->
            InteractivePlaceholderChip(
                placeholder = placeholder,
                onClick = { onInsertPlaceholder(placeholder) },
                isRequired = placeholder in Template.REQUIRED_PLACEHOLDERS,
            )
        }
    }
}

@Composable
internal fun MessageContentLauncher(
    contentText: String,
    contentError: String?,
    onOpenEditor: () -> Unit,
) {
    Surface(
        onClick = onOpenEditor,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border =
            BorderStroke(
                width = 1.dp,
                color =
                    if (contentError == null) {
                        MaterialTheme.colorScheme.outlineVariant
                    } else {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                    },
            ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MessagePreviewHeader()
            Text(
                text = stringResource(R.string.ux_template_message_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text =
                    if (contentText.isBlank()) {
                        AnnotatedString(stringResource(R.string.hint_template_empty_content))
                    } else {
                        readableTemplate(contentText)
                    },
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (contentText.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )

            if (contentError != null) {
                Text(
                    text = contentError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun MessagePreviewHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.label_message),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.action_edit_message),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
