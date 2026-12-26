package com.kingpaging.qwelcome.ui.templates

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.navigation.Navigator
import com.kingpaging.qwelcome.ui.EventEmission
import com.kingpaging.qwelcome.ui.components.failed
import com.kingpaging.qwelcome.ui.components.worked
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListEvent
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListViewModel
import com.kingpaging.qwelcome.viewmodel.templates.filterAndOrderTemplates
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Suppress("FunctionNaming")
@Composable
fun TemplateListRoute(
    viewModel: TemplateListViewModel,
    onBack: () -> Unit,
    onOpenEditor: (String) -> Unit,
    onAddTemplates: (fromClipboard: Boolean) -> Unit,
    onTemplateChosen: () -> Unit,
    saved: SavedTemplate? = null,
    onSavedShown: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val savedTemplateId = remember { mutableStateOf<String?>(null) }
    if (saved != null) SideEffect { savedTemplateId.value = saved.id }
    val chooseTemplate: (String) -> Unit = {
        onTemplateChosen()
        viewModel.setActiveTemplate(it)
    }

    CollectTemplateListEffects(
        viewModel = viewModel,
        snackbarHostState = snackbarHostState,
        onOpenEditor = onOpenEditor,
        onUse = chooseTemplate,
        saved = saved,
        onSavedShown = onSavedShown,
    )

    TemplateListScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onOpenEditor = onOpenEditor,
        onAddTemplates = onAddTemplates,
        onDeleteTemplate = viewModel::deleteTemplate,
        onDismissDeleteConfirmation = viewModel::dismissDeleteConfirmation,
        onUpdateSearchQuery = viewModel::updateSearchQuery,
        onSetActiveTemplate = chooseTemplate,
        onDuplicateTemplate = viewModel::duplicateTemplate,
        onShareAsText = viewModel::shareAsText,
        onShareAsFile = viewModel::shareAsFile,
        onShowDeleteConfirmation = viewModel::showDeleteConfirmation,
        savedTemplateId = savedTemplateId.value,
    )
}

@Suppress("FunctionNaming", "LocalContextGetResourceValueCall")
@Composable
private fun CollectTemplateListEffects(
    viewModel: TemplateListViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenEditor: (String) -> Unit,
    onUse: (String) -> Unit,
    saved: SavedTemplate?,
    onSavedShown: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val currentOnOpenEditor by rememberUpdatedState(onOpenEditor)
    val currentOnUse by rememberUpdatedState(onUse)
    val scope = rememberCoroutineScope()
    var snackbarJob by remember { mutableStateOf<Job?>(null) }
    val eventEmission by remember(viewModel) {
        viewModel.events.map(::EventEmission)
    }.collectAsStateWithLifecycle(initialValue = null)

    fun show(event: TemplateListEvent) {
        val snackbar = event.toSnackbar(context) ?: return
        // Only the latest change can be undone, so its bar replaces an older one instead of queueing.
        snackbarJob?.cancel()
        snackbarJob =
            scope.launch {
                if (event.isProblem()) haptic.failed() else haptic.worked()
                val result =
                    snackbarHostState.showSnackbar(
                        message = snackbar.message,
                        actionLabel = snackbar.actionLabel,
                        duration = snackbar.duration,
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    event.performSnackbarAction(viewModel, currentOnOpenEditor, currentOnUse)
                }
            }
    }

    LaunchedEffect(eventEmission) {
        val event = eventEmission?.event ?: return@LaunchedEffect
        if (!event.handToOtherApp(navigator, context)) show(event)
    }

    LaunchedEffect(saved) {
        if (saved == null) return@LaunchedEffect
        val state = viewModel.uiState.first { state -> state.templates.any { it.id == saved.id } }
        val template = state.templates.first { it.id == saved.id }
        // A search from before may leave out the new name, and then the card could not be seen.
        if (filterAndOrderTemplates(listOf(template), "", state.searchQuery).isEmpty()) viewModel.updateSearchQuery("")
        show(TemplateListEvent.TemplateSaved(template, saved.isNew, canBeUsed = saved.id != state.activeTemplateId))
        onSavedShown()
    }
}

/** What the editor has just stored, handed over by the navigation. */
data class SavedTemplate(
    val id: String,
    val isNew: Boolean,
)

private fun TemplateListEvent.handToOtherApp(
    navigator: Navigator,
    context: Context,
): Boolean {
    when (this) {
        is TemplateListEvent.TextReady ->
            navigator.shareText(text, chooserTitle = context.getString(R.string.share_templates_title))
        is TemplateListEvent.FileReady -> navigator.shareFile(uri, "application/json", fileName, subject)
        else -> return false
    }
    return true
}

private data class TemplateSnackbar(
    val message: String,
    val actionLabel: String? = null,
    val duration: SnackbarDuration = SnackbarDuration.Short,
)

private fun TemplateListEvent.toSnackbar(context: Context): TemplateSnackbar? =
    when (this) {
        is TemplateListEvent.Error ->
            TemplateSnackbar(
                message = checkNotNull(toTemplateErrorMessage(context)),
                duration = SnackbarDuration.Long,
            )
        is TemplateListEvent.TemplateDeleted ->
            TemplateSnackbar(
                context.getString(R.string.toast_template_deleted, name),
            )
        is TemplateListEvent.TemplateDuplicated ->
            TemplateSnackbar(
                context.getString(R.string.toast_template_duplicated, template.name),
            )
        is TemplateListEvent.ActiveTemplateChanged ->
            TemplateSnackbar(
                message = context.getString(R.string.toast_template_active, template.name),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Long,
            )
        is TemplateListEvent.TemplateSelectionBlocked ->
            TemplateSnackbar(
                message = checkNotNull(toTemplateErrorMessage(context)),
                actionLabel = context.getString(R.string.action_fix),
                duration = SnackbarDuration.Long,
            )
        is TemplateListEvent.TemplateSaved ->
            TemplateSnackbar(
                message =
                    context.getString(
                        if (isNew) R.string.toast_template_created else R.string.toast_template_updated,
                        template.name,
                    ),
                actionLabel = if (canBeUsed) context.getString(R.string.action_use_now) else null,
                duration = if (canBeUsed) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        is TemplateListEvent.ShareBlocked ->
            TemplateSnackbar(
                message = checkNotNull(toTemplateErrorMessage(context)),
                actionLabel = context.getString(R.string.action_fix),
                duration = SnackbarDuration.Long,
            )
        is TemplateListEvent.TextReady, is TemplateListEvent.FileReady -> null
    }

private fun TemplateListEvent.isProblem(): Boolean =
    this is TemplateListEvent.Error ||
        this is TemplateListEvent.TemplateSelectionBlocked ||
        this is TemplateListEvent.ShareBlocked

private fun TemplateListEvent.performSnackbarAction(
    viewModel: TemplateListViewModel,
    onOpenEditor: (String) -> Unit,
    onUse: (String) -> Unit,
) {
    when (this) {
        is TemplateListEvent.ActiveTemplateChanged -> viewModel.undoTemplateSelection(change)
        is TemplateListEvent.TemplateSelectionBlocked -> onOpenEditor(template.id)
        is TemplateListEvent.ShareBlocked -> onOpenEditor(template.id)
        is TemplateListEvent.TemplateSaved -> onUse(template.id)
        else -> Unit
    }
}
