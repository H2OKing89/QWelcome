package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.ui.components.BrandHeader
import com.kingpaging.qwelcome.ui.components.CenteredFormColumn
import com.kingpaging.qwelcome.ui.components.CyberpunkBackdrop
import com.kingpaging.qwelcome.ui.components.NeonTopAppBar
import com.kingpaging.qwelcome.ui.components.QrCodeBottomSheet
import com.kingpaging.qwelcome.util.WifiQrGenerator
import com.kingpaging.qwelcome.util.rememberHapticFeedback
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionUiState
import kotlinx.coroutines.launch

// Just above Android's 1.3 step, the last one where "New customer" leaves room for the app name at 320dp.
private const val COMPACT_HEADER_FONT_SCALE = 1.31f

internal class FormFieldFocusTarget {
    val focusRequester = FocusRequester()
    val bringIntoViewRequester = BringIntoViewRequester()
}

internal class CustomerFormFocusTargets {
    val customerName = FormFieldFocusTarget()
    val customerPhone = FormFieldFocusTarget()
    val ssid = FormFieldFocusTarget()
    val password = FormFieldFocusTarget()
    val accountNumber = FormFieldFocusTarget()

    fun of(field: IntakeField): FormFieldFocusTarget =
        when (field) {
            IntakeField.CUSTOMER_NAME -> customerName
            IntakeField.CUSTOMER_PHONE -> customerPhone
            IntakeField.ACCOUNT_NUMBER -> accountNumber
            IntakeField.SSID -> ssid
            IntakeField.PASSWORD -> password
        }

    fun firstInvalid(uiState: CustomerIntakeUiState): FormFieldFocusTarget? =
        when {
            uiState.customerNameError != null -> customerName
            uiState.customerPhoneError != null -> customerPhone
            uiState.accountNumberError != null -> accountNumber
            else -> firstInvalidForQr(uiState)
        }

    fun firstInvalidForQr(uiState: CustomerIntakeUiState): FormFieldFocusTarget? =
        when {
            uiState.ssidError != null -> ssid
            uiState.passwordError != null -> password
            else -> null
        }
}

internal data class CustomerIntakeActions(
    val onDismissQr: () -> Unit,
    val onClearForm: () -> Unit,
    val onTemplateSelected: (String) -> Unit,
    val onCustomerNameChanged: (String) -> Unit,
    val onCustomerPhoneChanged: (String) -> Unit,
    val onSsidChanged: (String) -> Unit,
    val onSecurityTypeChanged: (WifiQrGenerator.SecurityType) -> Unit,
    val onHiddenNetworkChanged: (Boolean) -> Unit,
    val onPasswordChanged: (String) -> Unit,
    val onPasswordVisibilityToggle: () -> Unit,
    val onAccountNumberChanged: (String) -> Unit,
    val onPasted: (IntakeField) -> Unit,
    val onFieldLeft: (IntakeField) -> Unit,
    val onSmsClick: () -> Unit,
    val onShareClick: () -> Unit,
    val onCopyClick: () -> Unit,
    val onShowQr: () -> Unit,
)

@Suppress("FunctionNaming", "LongMethod", "LongParameterList")
@Composable
internal fun CustomerIntakeScreen(
    uiState: CustomerIntakeUiState,
    formNumber: Int,
    templateUiState: TemplateSelectionUiState,
    snackbarHostState: SnackbarHostState,
    formFocusTargets: CustomerFormFocusTargets,
    copySuccess: Boolean,
    actions: CustomerIntakeActions,
    onOpenSettings: () -> Unit,
    onOpenTemplates: () -> Unit = {},
    onPasteTemplate: () -> Unit = {},
) {
    val hapticFeedback = rememberHapticFeedback()
    val activeTemplate = templateUiState.templates.find { it.id == templateUiState.activeTemplateId }
    val templateContent = activeTemplate?.content.orEmpty()
    val compactHeader = LocalDensity.current.fontScale >= COMPACT_HEADER_FONT_SCALE
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var advancedWifiOptionsExpanded by rememberSaveable { mutableStateOf(false) }
    var securityDropdownExpanded by remember { mutableStateOf(false) }
    var templateDropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.clearedForPrivacy) {
        if (uiState.clearedForPrivacy) {
            // The same fresh start as New customer. The note is at the top, so the form has to be there.
            focusManager.clearFocus()
            advancedWifiOptionsExpanded = false
            securityDropdownExpanded = false
            templateDropdownExpanded = false
            scrollState.scrollTo(0)
            // Once more a frame later: without touch, Android gives the cleared focus to another field.
            // That field scrolls itself into view, and would take the note off the screen.
            withFrameNanos {}
            scrollState.scrollTo(0)
        }
    }

    if (uiState.showQrSheet) {
        QrCodeBottomSheet(
            ssid = uiState.ssid,
            password = if (uiState.isOpenNetwork) "" else uiState.password,
            isOpenNetwork = uiState.isOpenNetwork,
            securityType = uiState.securityType,
            isHiddenNetwork = uiState.isHiddenNetwork,
            onDismiss = actions.onDismissQr,
        )
    }

    CyberpunkBackdrop {
        Scaffold(
            modifier = Modifier.imePadding(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                NeonTopAppBar(
                    title = { BrandHeader() },
                    actions = {
                        val newCustomerDescription = stringResource(R.string.content_desc_new_customer)
                        TextButton(
                            onClick = {
                                hapticFeedback()
                                focusManager.clearFocus()
                                advancedWifiOptionsExpanded = false
                                securityDropdownExpanded = false
                                actions.onClearForm()
                                scope.launch { scrollState.animateScrollTo(0) }
                            },
                            modifier =
                                Modifier
                                    // Keeps a tap that misses Settings from clearing the form.
                                    .padding(end = 8.dp)
                                    .sizeIn(minHeight = 48.dp)
                                    .semantics { contentDescription = newCustomerDescription },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            colors =
                                ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                        ) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(
                                    if (compactHeader) {
                                        R.string.intake_new_customer_compact
                                    } else {
                                        R.string.intake_new_customer
                                    },
                                ),
                            )
                        }
                        IconButton(
                            onClick = {
                                hapticFeedback()
                                onOpenSettings()
                            },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.content_desc_settings),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            bottomBar = {
                CustomerIntakeActionBar(
                    customerPhone = uiState.customerPhone,
                    copySuccess = copySuccess,
                    onSmsClick = {
                        hapticFeedback()
                        actions.onSmsClick()
                    },
                    onShowQrClick = {
                        hapticFeedback()
                        actions.onShowQr()
                    },
                    onShareClick = {
                        hapticFeedback()
                        actions.onShareClick()
                    },
                    onCopyClick = {
                        hapticFeedback()
                        actions.onCopyClick()
                    },
                )
            },
        ) { innerPadding ->
            CenteredFormColumn(
                padding = innerPadding,
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
                scrollState = scrollState,
            ) {
                Column {
                    CustomerIntakePrivacyNote(visible = uiState.clearedForPrivacy, scrollState = scrollState)
                    CustomerIntakeTemplateSelector(
                        templateUiState = templateUiState,
                        expanded = templateDropdownExpanded,
                        onExpandedChange = { templateDropdownExpanded = it },
                        onPasteTemplate = {
                            hapticFeedback()
                            templateDropdownExpanded = false
                            onPasteTemplate()
                        },
                        onTemplateSelected = {
                            hapticFeedback()
                            actions.onTemplateSelected(it)
                            templateDropdownExpanded = false
                        },
                        onManageTemplates = {
                            hapticFeedback()
                            templateDropdownExpanded = false
                            onOpenTemplates()
                        },
                    )
                }

                // Ctrl+Z would bring the previous customer back into a field that is used again.
                key(formNumber) {
                    CustomerFormFields(
                        uiState = uiState,
                        focusTargets = formFocusTargets,
                        passwordVisible = uiState.isPasswordVisible,
                        onCustomerNameChanged = actions.onCustomerNameChanged,
                        onCustomerPhoneChanged = actions.onCustomerPhoneChanged,
                        onSsidChanged = actions.onSsidChanged,
                        advancedWifiOptionsExpanded = advancedWifiOptionsExpanded,
                        onAdvancedWifiOptionsExpandedChange = { expanded ->
                            hapticFeedback()
                            advancedWifiOptionsExpanded = expanded
                            if (!expanded) securityDropdownExpanded = false
                        },
                        securityType = uiState.securityType,
                        securityDropdownExpanded = securityDropdownExpanded,
                        onSecurityDropdownExpandedChange = { securityDropdownExpanded = it },
                        onSecurityTypeChanged = {
                            hapticFeedback()
                            actions.onSecurityTypeChanged(it)
                        },
                        isHiddenNetwork = uiState.isHiddenNetwork,
                        onHiddenNetworkChanged = {
                            hapticFeedback()
                            actions.onHiddenNetworkChanged(it)
                        },
                        onPasswordChanged = actions.onPasswordChanged,
                        onPasswordVisibilityToggle = {
                            hapticFeedback()
                            actions.onPasswordVisibilityToggle()
                        },
                        onAccountNumberChanged = actions.onAccountNumberChanged,
                        onPasted = actions.onPasted,
                        onFieldLeft = actions.onFieldLeft,
                        requiresAccount =
                            MessageTemplate.usesPlaceholder(templateContent, MessageTemplate.KEY_ACCOUNT_NUMBER),
                        requiresPassword =
                            MessageTemplate.usesPlaceholder(templateContent, MessageTemplate.KEY_PASSWORD),
                    )
                }
            }
        }
    }
}
