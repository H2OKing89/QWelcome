@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle

/** Shares the template it was opened for, and others that are ticked. One that needs fixing cannot be ticked. */
@Composable
internal fun ShareTemplatesDialog(
    templates: List<Template>,
    openedForId: String,
    onShareAsFile: (List<String>) -> Unit,
    onShareAsText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val shareableIds =
        remember(templates) { templates.filter { TemplateProblems.of(it.content).isEmpty }.map { it.id } }
    var tickedIds by rememberSaveable(openedForId) { mutableStateOf(listOf(openedForId)) }
    // In the order of the list, and without one that was deleted meanwhile.
    val chosenIds = shareableIds.filter { it in tickedIds }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            // Scrolls as a whole, so at large text the buttons can still be reached.
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.share_templates_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Hint(R.string.share_templates_hint)
                templates.forEach { template ->
                    ShareableTemplate(
                        template = template,
                        isTicked = template.id in chosenIds,
                        canShare = template.id in shareableIds,
                        onTickedChange = { isTicked ->
                            tickedIds = if (isTicked) tickedIds + template.id else tickedIds - template.id
                        },
                    )
                }
                ShareButtons(chosenIds, onShareAsFile, onShareAsText)
                NeonButton(
                    onClick = onDismiss,
                    style = NeonButtonStyle.TERTIARY,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    }
}

@Composable
private fun ShareButtons(
    chosenIds: List<String>,
    onShareAsFile: (List<String>) -> Unit,
    onShareAsText: (String) -> Unit,
) {
    val count = chosenIds.size
    NeonButton(
        onClick = { onShareAsFile(chosenIds) },
        enabled = count > 0,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(pluralStringResource(R.plurals.share_as_file, maxOf(count, 1), count)) }
    Hint(R.string.share_as_file_hint)
    NeonButton(
        onClick = { chosenIds.singleOrNull()?.let(onShareAsText) },
        enabled = count == 1,
        style = NeonButtonStyle.SECONDARY,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.share_as_text)) }
    Hint(if (count > 1) R.string.share_as_text_one else R.string.share_as_text_hint)
}

@Composable
private fun ShareableTemplate(
    template: Template,
    isTicked: Boolean,
    canShare: Boolean,
    onTickedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(isTicked, enabled = canShare, role = Role.Checkbox, onValueChange = onTickedChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = isTicked, onCheckedChange = null, enabled = canShare)
        Column {
            Text(template.name, style = MaterialTheme.typography.bodyLarge)
            if (!canShare) Hint(R.string.share_needs_fixing)
        }
    }
}

@Composable
private fun Hint(textResId: Int) {
    Text(
        stringResource(textResId),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
