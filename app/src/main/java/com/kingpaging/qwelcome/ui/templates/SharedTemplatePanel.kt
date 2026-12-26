@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SharedOutcome
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.data.TemplateText
import com.kingpaging.qwelcome.ui.components.NeonPanel
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesUiState

@Composable
internal fun SharedTemplatePanel(
    outcome: SharedOutcome,
    state: AddTemplatesUiState.Review,
    onChooseReplace: (SharedOutcome.Changed, Boolean) -> Unit,
) {
    val shared = outcome.incoming
    NeonPanel(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(outcome)
        Explanation(outcome, state.inUseId)
        if (state.read.isUntitled) Warning(stringResource(R.string.add_no_title))
        if (shared.id in state.read.cutOffIds) Warning(stringResource(R.string.add_cut_off))
        val problems = remember(shared.content) { TemplateProblems.of(shared.content) }
        if (!problems.isEmpty && outcome !is SharedOutcome.AlreadyThere) {
            val reason = problems.describe(AndroidResourceProvider(LocalContext.current))
            Warning(stringResource(R.string.add_fix_first, reason))
        }
        when (outcome) {
            is SharedOutcome.Added -> MessageBox(shared)
            is SharedOutcome.AlreadyThere -> {
                var isOpen by rememberSaveable { mutableStateOf(false) }
                OpenButton(isOpen, R.string.add_show_text, R.string.add_hide_text) { isOpen = !isOpen }
                if (isOpen) MessageBox(shared)
            }
            is SharedOutcome.Changed -> {
                MessageBox(shared)
                ChangedChoice(outcome, state.inUseId, enabled = !state.isSaving, onChooseReplace)
            }
        }
    }
}

@Composable
private fun PanelHeader(outcome: SharedOutcome) {
    val colors = MaterialTheme.colorScheme
    val (label, background, content) =
        when (outcome) {
            is SharedOutcome.Added ->
                Triple(R.string.status_new, colors.secondaryContainer, colors.onSecondaryContainer)
            is SharedOutcome.Changed ->
                Triple(R.string.status_changed, colors.tertiaryContainer, colors.onTertiaryContainer)
            is SharedOutcome.AlreadyThere ->
                Triple(R.string.status_have, colors.surfaceContainerHighest, colors.onSurfaceVariant)
        }
    NameWithStatus(outcome.incoming.name, stringResource(label), background, content)
}

/** The name of a template with a coloured status behind it. */
@Composable
internal fun NameWithStatus(
    name: String,
    status: String,
    background: Color,
    content: Color,
) {
    // At large text the status moves under the name.
    FlowRow(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = MaterialTheme.typography.titleMedium)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = background, contentColor = content) {
            Text(
                status,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun Explanation(
    outcome: SharedOutcome,
    inUseId: String,
) {
    val sharedName = outcome.incoming.name
    val mineNamed: @Composable (Template) -> String? = { mine ->
        stringResource(R.string.add_named, mine.name)
            .takeIf { TemplateText.nameKey(mine.name) != TemplateText.nameKey(sharedName) }
    }
    val sentences =
        when (outcome) {
            is SharedOutcome.Added ->
                listOf(
                    stringResource(R.string.add_name_taken, outcome.stored.name)
                        .takeIf { outcome.stored.name != sharedName },
                )
            is SharedOutcome.AlreadyThere -> listOf(stringResource(R.string.add_have), mineNamed(outcome.mine))
            is SharedOutcome.Changed ->
                listOf(
                    stringResource(R.string.add_changed),
                    mineNamed(outcome.mine),
                    stringResource(R.string.add_in_use).takeIf { outcome.mine.id == inUseId },
                )
        }.filterNotNull()
    if (sentences.isNotEmpty()) {
        Text(sentences.joinToString(" "), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Keep both or Replace. The own text opens below the choice, so the row that was tapped stays where it is. */
@Composable
private fun ChangedChoice(
    outcome: SharedOutcome.Changed,
    inUseId: String,
    enabled: Boolean,
    onChooseReplace: (SharedOutcome.Changed, Boolean) -> Unit,
) {
    var isMineOpen by rememberSaveable { mutableStateOf(false) }
    if (outcome.canReplace) {
        // The name for Keep both is not known while Replace is chosen, and the row must keep its height.
        var copyName by rememberSaveable { mutableStateOf(outcome.stored.name) }
        if (!outcome.replacesMine) copyName = outcome.stored.name
        Column(Modifier.selectableGroup()) {
            Choice(
                label = stringResource(R.string.add_keep_both),
                hint = stringResource(R.string.add_keep_both_hint, copyName),
                selected = !outcome.replacesMine,
                enabled = enabled,
            ) { onChooseReplace(outcome, false) }
            Choice(
                label = stringResource(R.string.add_replace, outcome.mine.name),
                hint =
                    stringResource(
                        if (outcome.mine.id == inUseId) R.string.add_replace_hint_in_use else R.string.add_replace_hint,
                    ),
                selected = outcome.replacesMine,
                enabled = enabled,
            ) {
                // Nobody should delete a text without having seen it.
                isMineOpen = true
                onChooseReplace(outcome, true)
            }
        }
    } else {
        Text(stringResource(R.string.add_keep_both_hint, outcome.stored.name))
    }
    OpenButton(isMineOpen, R.string.add_show_mine, R.string.add_hide_mine) { isMineOpen = !isMineOpen }
    if (isMineOpen) {
        Text(
            stringResource(R.string.add_mine_heading, outcome.mine.name),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        MessageBox(outcome.mine)
    }
}

@Composable
private fun Choice(
    label: String,
    hint: String,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun OpenButton(
    isOpen: Boolean,
    showLabel: Int,
    hideLabel: Int,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick) {
        Icon(if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
        Text(stringResource(if (isOpen) hideLabel else showLabel), modifier = Modifier.padding(start = 8.dp))
    }
}

/** The whole text, with the names of the details. */
@Composable
internal fun MessageBox(template: Template) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            readableTemplate(template.content),
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Warning(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}
