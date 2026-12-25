package com.kingpaging.qwelcome.ui.templates

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalSoundPlayer
import com.kingpaging.qwelcome.navigation.Navigator
import com.kingpaging.qwelcome.ui.EventEmission
import com.kingpaging.qwelcome.util.SoundPlayer
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListEvent
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListViewModel
import kotlinx.coroutines.Job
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
) {
    val soundPlayer = LocalSoundPlayer.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    CollectTemplateListEffects(
        viewModel = viewModel,
        soundPlayer = soundPlayer,
        snackbarHostState = snackbarHostState,
        onOpenEditor = onOpenEditor,
    )

    TemplateListScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onOpenEditor = onOpenEditor,
        onAddTemplates = onAddTemplates,
        onDeleteTemplate = viewModel::deleteTemplate,
        onDismissDeleteConfirmation = viewModel::dismissDeleteConfirmation,
        onUpdateTagFilter = viewModel::updateTagFilter,
        onClearTagFilter = viewModel::clearTagFilter,
        onRenameTemplate = viewModel::renameTemplate,
        onUpdateSearchQuery = viewModel::updateSearchQuery,
        onDismissTemplateLimitWarning = viewModel::dismissTemplateLimitWarning,
        onSetActiveTemplate = {
            onTemplateChosen()
            viewModel.setActiveTemplate(it)
        },
        onDuplicateAndEdit = viewModel::duplicateAndEdit,
        onDuplicateTemplate = viewModel::duplicateTemplate,
        onTextToColleague = viewModel::textToColleague,
        onShareAsText = viewModel::shareAsText,
        onShareAsFile = viewModel::shareAsFile,
        onShowDeleteConfirmation = viewModel::showDeleteConfirmation,
    )
}

@Suppress("FunctionNaming", "LocalContextGetResourceValueCall")
@Composable
private fun CollectTemplateListEffects(
    viewModel: TemplateListViewModel,
    soundPlayer: SoundPlayer,
    snackbarHostState: SnackbarHostState,
    onOpenEditor: (String) -> Unit,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val currentOnOpenEditor by rememberUpdatedState(onOpenEditor)
    val scope = rememberCoroutineScope()
    var snackbarJob by remember { mutableStateOf<Job?>(null) }
    val eventEmission by remember(viewModel) {
        viewModel.events.map(::EventEmission)
    }.collectAsStateWithLifecycle(initialValue = null)

    LaunchedEffect(eventEmission) {
        val event = eventEmission?.event ?: return@LaunchedEffect
        if (event is TemplateListEvent.TemplateDuplicated && event.openEditor) {
            currentOnOpenEditor(event.template.id)
            return@LaunchedEffect
        }
        if (event.handToOtherApp(navigator, context)) return@LaunchedEffect
        val snackbar = event.toSnackbar(context) ?: return@LaunchedEffect
        // Only the latest change can be undone, so its bar replaces an older one instead of queueing.
        snackbarJob?.cancel()
        snackbarJob =
            scope.launch {
                if (event.shouldBeep()) {
                    soundPlayer.playBeep()
                }
                val result =
                    snackbarHostState.showSnackbar(
                        message = snackbar.message,
                        actionLabel = snackbar.actionLabel,
                        duration = snackbar.duration,
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    event.performSnackbarAction(viewModel, currentOnOpenEditor)
                }
            }
    }
}

/** Messages gets no number, so it asks for the person and then shows the text to send. */
private fun TemplateListEvent.handToOtherApp(
    navigator: Navigator,
    context: Context,
): Boolean {
    when (this) {
        is TemplateListEvent.TextReady ->
            if (forMessages) {
                navigator.openSms(phoneNumber = "", message = text)
            } else {
                navigator.shareText(text, chooserTitle = context.getString(R.string.share_templates_title))
            }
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
        is TemplateListEvent.TemplateRenamed ->
            TemplateSnackbar(
                context.getString(R.string.toast_template_renamed, template.name),
            )
        is TemplateListEvent.ShareBlocked ->
            TemplateSnackbar(
                message = checkNotNull(toTemplateErrorMessage(context)),
                actionLabel = context.getString(R.string.action_fix),
                duration = SnackbarDuration.Long,
            )
        is TemplateListEvent.TextReady, is TemplateListEvent.FileReady -> null
    }

private fun TemplateListEvent.shouldBeep(): Boolean =
    this is TemplateListEvent.Error ||
        this is TemplateListEvent.TemplateSelectionBlocked ||
        this is TemplateListEvent.ShareBlocked

private fun TemplateListEvent.performSnackbarAction(
    viewModel: TemplateListViewModel,
    onOpenEditor: (String) -> Unit,
) {
    when (this) {
        is TemplateListEvent.ActiveTemplateChanged -> viewModel.undoTemplateSelection(change)
        is TemplateListEvent.TemplateSelectionBlocked -> onOpenEditor(template.id)
        is TemplateListEvent.ShareBlocked -> onOpenEditor(template.id)
        else -> Unit
    }
}
