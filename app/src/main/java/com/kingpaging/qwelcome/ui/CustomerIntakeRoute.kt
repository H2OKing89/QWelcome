package com.kingpaging.qwelcome.ui

import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalSoundPlayer
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.UiEvent
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Suppress("FunctionNaming", "LongMethod")
@Composable
fun CustomerIntakeRoute(
    onOpenSettings: () -> Unit,
    onOpenTemplates: () -> Unit = {},
    onPasteTemplate: () -> Unit = {},
) {
    val customerIntakeViewModel = LocalCustomerIntakeViewModel.current
    val templateSelectionViewModel = LocalTemplateSelectionViewModel.current
    val navigator = LocalNavigator.current
    val soundPlayer = LocalSoundPlayer.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by customerIntakeViewModel.uiState.collectAsStateWithLifecycle()
    val formNumber by customerIntakeViewModel.formNumber.collectAsStateWithLifecycle()
    val templateUiState by templateSelectionViewModel.uiState.collectAsStateWithLifecycle()
    val formFocusTargets = remember { CustomerFormFocusTargets() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    var undoJob by remember { mutableStateOf<Job?>(null) }
    var copySuccess by remember { mutableStateOf(false) }

    suspend fun showTemplateMessage(message: String) {
        soundPlayer.playBeep()
        if (undoJob?.isActive == true) {
            // Undo keeps the bar. Closing it would drop the previous customer's details for good.
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        } else {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Long)
        }
    }

    // The copy behind Undo is dropped when the next customer is started and when the app is left,
    // so the bar must not outlive it.
    LaunchedEffect(uiState.hasCustomerData) {
        if (uiState.hasCustomerData) undoJob?.cancel()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { undoJob?.cancel() }

    // Android 12 and later hide the app on Back. Older versions close it, which would discard the form.
    BackHandler(enabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.S && uiState.hasCustomerData) {
        activity?.moveTaskToBack(true)
    }

    LaunchedEffect(customerIntakeViewModel, lifecycleOwner) {
        var copySuccessResetJob: Job? = null
        customerIntakeViewModel.uiEvent
            .flowWithLifecycle(lifecycleOwner.lifecycle, Lifecycle.State.STARTED)
            .collect { event ->
                when (event) {
                    is UiEvent.CopySuccess -> {
                        copySuccessResetJob?.cancel()
                        copySuccess = true
                        copySuccessResetJob =
                            launch {
                                delay(COPY_SUCCESS_DURATION_MILLIS)
                                copySuccess = false
                            }
                    }
                    is UiEvent.ShowToast -> {
                        Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                    }
                    is UiEvent.TemplateBlocked -> launch { showTemplateMessage(event.toMessage(context)) }
                    is UiEvent.ValidationFailed -> {
                        soundPlayer.playBeep()
                        formFocusTargets.firstInvalid(customerIntakeViewModel.uiState.value)?.show()
                    }
                    is UiEvent.WifiDetailsInvalid -> {
                        soundPlayer.playBeep()
                        formFocusTargets.firstInvalidForQr(customerIntakeViewModel.uiState.value)?.show()
                    }
                    is UiEvent.ActionFailed -> soundPlayer.playBeep()
                }
            }
    }

    LaunchedEffect(templateSelectionViewModel, lifecycleOwner) {
        templateSelectionViewModel
            .events
            .flowWithLifecycle(lifecycleOwner.lifecycle, Lifecycle.State.STARTED)
            // A newer message replaces the one on screen instead of queueing behind it.
            .collectLatest { event ->
                showTemplateMessage(event.toMessage(context))
            }
    }

    CustomerIntakeScreen(
        uiState = uiState,
        formNumber = formNumber,
        templateUiState = templateUiState,
        snackbarHostState = snackbarHostState,
        formFocusTargets = formFocusTargets,
        copySuccess = copySuccess,
        actions =
            CustomerIntakeActions(
                onDismissQr = { customerIntakeViewModel.setShowQrSheet(false) },
                onClearForm = {
                    customerIntakeViewModel.onNewCustomerClicked(navigator)?.let { undoToken ->
                        undoJob?.cancel()
                        snackbarHostState.currentSnackbarData?.dismiss()
                        undoJob =
                            scope.launch {
                                try {
                                    val result =
                                        snackbarHostState.showSnackbar(
                                            message = resources.getString(R.string.toast_form_cleared),
                                            actionLabel = resources.getString(R.string.action_undo),
                                            duration = SnackbarDuration.Long,
                                        )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        customerIntakeViewModel.undoClearForm(undoToken)
                                    }
                                } finally {
                                    customerIntakeViewModel.discardClearFormUndo(undoToken)
                                }
                            }
                    }
                },
                onTemplateSelected = {
                    // Choosing a template is part of filling in the form, here and in the library.
                    customerIntakeViewModel.recordUserActivity()
                    templateSelectionViewModel.selectTemplate(it)
                },
                onCustomerNameChanged = customerIntakeViewModel::onCustomerNameChanged,
                onCustomerPhoneChanged = customerIntakeViewModel::onCustomerPhoneChanged,
                onSsidChanged = customerIntakeViewModel::onSsidChanged,
                onSecurityTypeChanged = customerIntakeViewModel::onSecurityTypeChanged,
                onHiddenNetworkChanged = customerIntakeViewModel::onHiddenNetworkChanged,
                onPasswordChanged = customerIntakeViewModel::onPasswordChanged,
                onPasswordVisibilityToggle = customerIntakeViewModel::onPasswordVisibilityToggled,
                onAccountNumberChanged = customerIntakeViewModel::onAccountNumberChanged,
                // Not the uiState of this screen: that one is still from before the paste.
                onPasted = { formFocusTargets.moveOn(customerIntakeViewModel.uiState.value, pasted = it, context) },
                onFieldLeft = customerIntakeViewModel::onFieldLeft,
                onSmsClick = { customerIntakeViewModel.onSmsClicked(navigator) },
                onShareClick = { customerIntakeViewModel.onShareClicked(navigator) },
                onCopyClick = { customerIntakeViewModel.onCopyClicked(navigator) },
                onShowQr = customerIntakeViewModel::onShowQrClicked,
            ),
        onOpenSettings = onOpenSettings,
        onOpenTemplates = onOpenTemplates,
        onPasteTemplate = onPasteTemplate,
    )
}

private const val COPY_SUCCESS_DURATION_MILLIS = 1_500L

private suspend fun FormFieldFocusTarget.show() {
    focusRequester.requestFocus()
    bringIntoViewRequester.bringIntoView()
}

private fun CustomerFormFocusTargets.moveOn(
    form: CustomerIntakeUiState,
    pasted: IntakeField,
    context: Context,
) {
    // With a screen reader the cursor must not leave the field that is being read out.
    val accessibility = context.getSystemService(AccessibilityManager::class.java)
    if (accessibility?.isTouchExplorationEnabled == true) return
    form.fieldToFillAfter(pasted)?.let { of(it).focusRequester.requestFocus() }
}

private fun TemplateSelectionEvent.toMessage(context: Context): String =
    when (this) {
        is TemplateSelectionEvent.Error -> message
        is TemplateSelectionEvent.SelectionBlocked ->
            context.getString(
                R.string.error_template_cannot_use,
                template.name,
                problems.describe(AndroidResourceProvider(context)),
            )
    }

private fun UiEvent.TemplateBlocked.toMessage(context: Context): String =
    context.getString(
        R.string.error_template_cannot_send,
        template.name,
        problems.describe(AndroidResourceProvider(context)),
    )
