@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.templates

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SharedOutcome
import com.kingpaging.qwelcome.ui.components.CyberpunkBackdrop
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle
import com.kingpaging.qwelcome.ui.components.NeonTopAppBar
import com.kingpaging.qwelcome.ui.components.failed
import com.kingpaging.qwelcome.ui.components.worked
import com.kingpaging.qwelcome.ui.theme.LocalCyberColors
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesUiState

/**
 * Shows each shared template in full before anything is stored.
 *
 * @param onRetry null when there is nothing to try again, for a file that another app opened.
 */
@Suppress("LongParameterList")
@Composable
fun AddTemplatesScreen(
    uiState: AddTemplatesUiState,
    isFile: Boolean,
    onRetry: (() -> Unit)?,
    onChooseReplace: (SharedOutcome.Changed, Boolean) -> Unit,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
) {
    // While storing, leaving would hide whether it worked. It takes a moment only.
    val isSaving = (uiState as? AddTemplatesUiState.Review)?.isSaving == true
    val close = { if (!isSaving) onClose() }
    BackHandler { close() }
    val haptic = LocalHapticFeedback.current
    // Set by the tap, so that a page that is only shown again does not buzz. Turning the phone while the
    // templates are stored must not lose it.
    var waitsForResult by rememberSaveable { mutableStateOf(false) }
    val confirm = {
        waitsForResult = true
        onConfirm()
    }
    LaunchedEffect(uiState) {
        val worked = uiState is AddTemplatesUiState.Added
        val failed = (uiState as? AddTemplatesUiState.Review)?.saveFailed == true
        if (waitsForResult && (worked || failed)) {
            waitsForResult = false
            if (worked) haptic.worked() else haptic.failed()
        }
    }
    val count = (uiState as? AddTemplatesUiState.Review)?.outcomes?.size ?: 1

    CyberpunkBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                NeonTopAppBar(
                    title = { Text(pluralStringResource(R.plurals.add_template_title, count)) },
                    navigationIcon = {
                        IconButton(onClick = close) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.content_desc_back),
                            )
                        }
                    },
                )
            },
        ) { padding ->
            // One list and nothing around it that scrolls or fades: choosing Replace must not move the page.
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .consumeWindowInsets(padding)
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (uiState) {
                    AddTemplatesUiState.Reading -> item(key = "reading") { Reading(onClose) }
                    is AddTemplatesUiState.Unusable ->
                        item(key = "unusable") { Unusable(uiState, isFile, onRetry, onClose) }
                    is AddTemplatesUiState.Review -> review(uiState, isFile, onChooseReplace, confirm, close)
                    is AddTemplatesUiState.Added -> item(key = "added") { Added(uiState, onClose) }
                }
            }
        }
    }
}

@Composable
private fun Reading(onClose: () -> Unit) {
    Centered {
        CircularProgressIndicator()
        Text(stringResource(R.string.add_reading), style = MaterialTheme.typography.bodyLarge)
        NeonButton(onClick = onClose, style = NeonButtonStyle.TERTIARY) { Text(stringResource(R.string.action_cancel)) }
    }
}

@Composable
private fun Unusable(
    reason: AddTemplatesUiState.Unusable,
    isFile: Boolean,
    onRetry: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val (title, help) =
        when (reason) {
            AddTemplatesUiState.Unusable.NOT_FOUND ->
                if (isFile) {
                    R.string.add_not_found_file to null
                } else {
                    R.string.add_not_found_text to R.string.add_not_found_text_help
                }
            AddTemplatesUiState.Unusable.DAMAGED ->
                (if (isFile) R.string.add_damaged_file else R.string.add_damaged_text) to R.string.add_ask_again
            AddTemplatesUiState.Unusable.NEWER -> R.string.add_newer to R.string.add_newer_help
            AddTemplatesUiState.Unusable.TOO_BIG -> R.string.add_too_big to R.string.add_too_big_help
            AddTemplatesUiState.Unusable.UNREADABLE ->
                R.string.add_unreadable to
                    if (isFile) R.string.add_unreadable_file_help else R.string.add_unreadable_text_help
        }
    Centered {
        PageTitle(stringResource(title))
        help?.let { Paragraph(stringResource(it)) }
        Paragraph(stringResource(R.string.add_nothing_changed))
        if (onRetry != null) {
            NeonButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (isFile) R.string.action_choose_other_file else R.string.action_paste_again))
            }
        }
        NeonButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(),
            style = if (onRetry == null) NeonButtonStyle.PRIMARY else NeonButtonStyle.TERTIARY,
        ) { Text(stringResource(R.string.action_close)) }
    }
}

private fun LazyListScope.review(
    state: AddTemplatesUiState.Review,
    isFile: Boolean,
    onChooseReplace: (SharedOutcome.Changed, Boolean) -> Unit,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
) {
    item(key = "intro") { ReviewIntro(state, isFile) }
    items(state.outcomes, key = { "shared:${it.incoming.id}" }) { outcome ->
        SharedTemplatePanel(outcome, state, onChooseReplace)
    }
    item(key = "actions") { ReviewActions(state, onConfirm, onClose) }
}

@Composable
private fun ReviewIntro(
    state: AddTemplatesUiState.Review,
    isFile: Boolean,
) {
    val count = state.outcomes.size
    val countText =
        pluralStringResource(
            if (isFile) R.plurals.add_intro_count_file else R.plurals.add_intro_count_text,
            count,
            count,
        ).takeIf { count > 1 }
    val canReplace = state.outcomes.any { it is SharedOutcome.Changed && it.canReplace }
    val promise = stringResource(if (canReplace) R.string.add_intro_choice else R.string.add_intro)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(listOfNotNull(countText, promise).joinToString(" "), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.read.fromFullBackup) Text(stringResource(R.string.add_backup_note))
        if (state.read.fromNewerApp) Text(stringResource(R.string.add_newer_note))
    }
}

@Composable
private fun ReviewActions(
    state: AddTemplatesUiState.Review,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
) {
    val replaced = state.outcomes.count { it.isReplacing }
    val added = state.outcomes.count { it.toStore != null } - replaced
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (added + replaced == 0) {
            NeonButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_close))
            }
            return@Column
        }
        Text(pluralStringResource(R.plurals.add_read_it, added + replaced))
        if (state.saveFailed) {
            Text(
                stringResource(R.string.add_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        NeonButton(
            onClick = onConfirm,
            enabled = !state.isSaving && !state.isPlanning,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                countText(
                    added,
                    replaced,
                    R.plurals.add_confirm,
                    R.plurals.replace_confirm,
                    R.string.add_and_replace_confirm,
                ),
            )
        }
        NeonButton(onClick = onClose, style = NeonButtonStyle.TERTIARY, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}

@Composable
private fun Added(
    state: AddTemplatesUiState.Added,
    onClose: () -> Unit,
) {
    val replaced = state.outcomes.count { it.isReplacing }
    val stored = state.outcomes.mapNotNull { it.toStore }
    val changedInUse = stored.any { it.id == state.inUse.id }
    Centered {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = LocalCyberColors.current.success,
            modifier = Modifier.size(72.dp),
        )
        PageTitle(
            countText(
                stored.size - replaced,
                replaced,
                R.plurals.added_title,
                R.plurals.replaced_title,
                R.string.added_and_replaced_title,
            ),
        )
        Paragraph(stored.joinToString("\n") { it.name })
        Paragraph(
            stringResource(
                if (changedInUse) R.string.added_in_use_changed else R.string.added_still_using,
                state.inUse.name,
            ),
        )
        NeonButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_done)) }
    }
}

private val SharedOutcome.isReplacing: Boolean get() = this is SharedOutcome.Changed && replacesMine

@Composable
private fun countText(
    added: Int,
    replaced: Int,
    addedText: Int,
    replacedText: Int,
    bothText: Int,
): String =
    when {
        replaced == 0 -> pluralStringResource(addedText, added, added)
        added == 0 -> pluralStringResource(replacedText, replaced, replaced)
        else -> stringResource(bothText, added, replaced)
    }

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) { content() }
}

@Composable
private fun PageTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
        modifier =
            Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
    )
}

@Composable
private fun Paragraph(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}
