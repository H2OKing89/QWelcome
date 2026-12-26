@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle
import com.kingpaging.qwelcome.ui.components.NeonDropdownMenuBox
import com.kingpaging.qwelcome.ui.components.NeonOutlinedField
import com.kingpaging.qwelcome.ui.components.NeonPanel
import com.kingpaging.qwelcome.ui.components.displayLabelResource
import com.kingpaging.qwelcome.ui.theme.WifiDetailStyle
import com.kingpaging.qwelcome.util.WifiQrGenerator
import kotlinx.coroutines.launch

@Composable
internal fun CustomerFormFields(
    uiState: CustomerIntakeUiState,
    focusTargets: CustomerFormFocusTargets,
    passwordVisible: Boolean,
    onCustomerNameChanged: (String) -> Unit,
    onCustomerPhoneChanged: (String) -> Unit,
    onSsidChanged: (String) -> Unit,
    advancedWifiOptionsExpanded: Boolean,
    onAdvancedWifiOptionsExpandedChange: (Boolean) -> Unit,
    securityType: WifiQrGenerator.SecurityType,
    securityDropdownExpanded: Boolean,
    onSecurityDropdownExpandedChange: (Boolean) -> Unit,
    onSecurityTypeChanged: (WifiQrGenerator.SecurityType) -> Unit,
    isHiddenNetwork: Boolean,
    onHiddenNetworkChanged: (Boolean) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onPasswordVisibilityToggle: () -> Unit,
    onAccountNumberChanged: (String) -> Unit,
    onPasted: (IntakeField) -> Unit,
    onFieldLeft: (IntakeField) -> Unit,
    requiresAccount: Boolean = false,
    requiresPassword: Boolean = false,
) {
    NeonPanel {
        CustomerSectionHeading()
        CustomerContactFields(
            uiState = uiState,
            focusTargets = focusTargets,
            onCustomerNameChanged = onCustomerNameChanged,
            onCustomerPhoneChanged = onCustomerPhoneChanged,
            onPasted = onPasted,
            onFieldLeft = onFieldLeft,
        )
        AccountNumberField(
            uiState = uiState,
            focusTargets = focusTargets,
            onAccountNumberChanged = onAccountNumberChanged,
            onPasted = { onPasted(IntakeField.ACCOUNT_NUMBER) },
            required = requiresAccount,
        )
    }
    NeonPanel {
        Text(
            stringResource(R.string.intake_wifi_section),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        WifiCredentialFields(
            uiState = uiState,
            focusTargets = focusTargets,
            passwordVisible = passwordVisible,
            onSsidChanged = onSsidChanged,
            onPasswordChanged = onPasswordChanged,
            onPasswordVisibilityToggle = onPasswordVisibilityToggle,
            onPasted = onPasted,
            onFieldLeft = onFieldLeft,
            requiresPassword = requiresPassword,
        )
        AdvancedWifiOptions(
            isHiddenNetwork = isHiddenNetwork,
            onHiddenNetworkChanged = onHiddenNetworkChanged,
            securityType = securityType,
            expanded = advancedWifiOptionsExpanded,
            onExpandedChange = onAdvancedWifiOptionsExpandedChange,
            securityDropdownExpanded = securityDropdownExpanded,
            onSecurityDropdownExpandedChange = onSecurityDropdownExpandedChange,
            onSecurityTypeChanged = onSecurityTypeChanged,
        )
    }
}

@Composable
private fun CustomerSectionHeading() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.intake_customer_section),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.intake_required_fields),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CustomerContactFields(
    uiState: CustomerIntakeUiState,
    focusTargets: CustomerFormFocusTargets,
    onCustomerNameChanged: (String) -> Unit,
    onCustomerPhoneChanged: (String) -> Unit,
    onPasted: (IntakeField) -> Unit,
    onFieldLeft: (IntakeField) -> Unit,
) {
    NeonOutlinedField(
        value = uiState.customerName,
        onValueChange = onCustomerNameChanged,
        onPasted = { onPasted(IntakeField.CUSTOMER_NAME) },
        label = { IntakeFieldLabel(R.string.label_customer_name, required = true) },
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                // A keyboard may replace a rare name with a common word.
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
        keyboardActions = KeyboardActions(onNext = { focusTargets.customerPhone.focusRequester.requestFocus() }),
        errorText = uiState.customerNameError,
        modifier =
            Modifier
                .focusRequester(focusTargets.customerName.focusRequester)
                .bringIntoViewRequester(focusTargets.customerName.bringIntoViewRequester),
    )

    NeonOutlinedField(
        value = uiState.customerPhone,
        onValueChange = onCustomerPhoneChanged,
        onPasted = { onPasted(IntakeField.CUSTOMER_PHONE) },
        label = { IntakeFieldLabel(R.string.label_customer_phone, required = false) },
        onLeft = { onFieldLeft(IntakeField.CUSTOMER_PHONE) },
        errorText = uiState.customerPhoneError,
        supportingText = {
            val digits = uiState.unfinishedPhoneDigits
            if (digits == null) {
                Text(stringResource(R.string.intake_phone_for_sms))
            } else {
                Text(
                    stringResource(R.string.intake_phone_digits, digits),
                    modifier = Modifier.semantics { hideFromAccessibility() },
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { focusTargets.accountNumber.focusRequester.requestFocus() }),
        modifier =
            Modifier
                .focusRequester(focusTargets.customerPhone.focusRequester)
                .bringIntoViewRequester(focusTargets.customerPhone.bringIntoViewRequester),
    )
}

@Composable
private fun WifiCredentialFields(
    uiState: CustomerIntakeUiState,
    focusTargets: CustomerFormFocusTargets,
    passwordVisible: Boolean,
    onSsidChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onPasswordVisibilityToggle: () -> Unit,
    onPasted: (IntakeField) -> Unit,
    onFieldLeft: (IntakeField) -> Unit,
    requiresPassword: Boolean,
) {
    val focusManager = LocalFocusManager.current
    var ssidFocused by remember { mutableStateOf(false) }
    val spaceHint =
        rememberSpaceHint(
            value = uiState.ssid,
            hasHiddenCharacter = uiState.ssidHasHiddenCharacter,
            hasOuterSpace = uiState.ssidHasOuterSpace,
            isFocused = ssidFocused,
            target = focusTargets.ssid,
        )
    NeonOutlinedField(
        value = uiState.ssid,
        onValueChange = onSsidChanged,
        onPasted = { onPasted(IntakeField.SSID) },
        textStyle = WifiDetailStyle,
        keyboardOptions =
            KeyboardOptions(
                autoCorrectEnabled = false,
                imeAction = if (uiState.isOpenNetwork) ImeAction.Done else ImeAction.Next,
            ),
        keyboardActions =
            KeyboardActions(
                onNext = { focusTargets.password.focusRequester.requestFocus() },
                onDone = { focusManager.clearFocus() },
            ),
        label = { IntakeFieldLabel(R.string.label_wifi_ssid, required = true) },
        errorText = uiState.ssidError,
        supportingText = if (spaceHint != null) ({ SpaceHint(spaceHint) }) else null,
        modifier =
            Modifier
                .onFocusChanged { ssidFocused = it.isFocused }
                .focusRequester(focusTargets.ssid.focusRequester)
                .bringIntoViewRequester(focusTargets.ssid.bringIntoViewRequester),
    )
    WifiPasswordField(
        uiState = uiState,
        focusTargets = focusTargets,
        passwordVisible = passwordVisible,
        onPasswordChanged = onPasswordChanged,
        onPasswordVisibilityToggle = onPasswordVisibilityToggle,
        onPasted = { onPasted(IntakeField.PASSWORD) },
        onFieldLeft = onFieldLeft,
        required = requiresPassword && !uiState.isOpenNetwork,
    )
}

@Composable
private fun WifiPasswordField(
    uiState: CustomerIntakeUiState,
    focusTargets: CustomerFormFocusTargets,
    passwordVisible: Boolean,
    onPasswordChanged: (String) -> Unit,
    onPasswordVisibilityToggle: () -> Unit,
    onPasted: () -> Unit,
    onFieldLeft: (IntakeField) -> Unit,
    required: Boolean,
) {
    val focusManager = LocalFocusManager.current
    var passwordFocused by remember { mutableStateOf(false) }
    val error =
        uiState.passwordError.takeIf {
            required || uiState.password.isNotEmpty() || uiState.passwordNeededForQr
        }
    val spaceHint =
        rememberSpaceHint(
            value = uiState.password,
            hasHiddenCharacter = uiState.passwordHasHiddenCharacter,
            hasOuterSpace = uiState.passwordHasOuterSpace,
            isFocused = passwordFocused,
            target = focusTargets.password,
        )
    NeonOutlinedField(
        value = if (uiState.isOpenNetwork) "" else uiState.password,
        onValueChange = onPasswordChanged,
        onPasted = onPasted,
        textStyle = WifiDetailStyle,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        label = { IntakeFieldLabel(R.string.label_wifi_password, required = required) },
        enabled = !uiState.isOpenNetwork,
        onLeft = { onFieldLeft(IntakeField.PASSWORD) },
        errorText = error,
        supportingText =
            when {
                uiState.isOpenNetwork -> ({ Text(stringResource(R.string.hint_password_disabled)) })
                spaceHint != null -> ({ SpaceHint(spaceHint) })
                else -> null
            },
        visualTransformation =
            if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
        trailingIcon = {
            if (!uiState.isOpenNetwork) {
                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                val description =
                    if (passwordVisible) R.string.content_desc_hide_password else R.string.content_desc_show_password
                IconButton(onClick = onPasswordVisibilityToggle) {
                    Icon(imageVector = image, contentDescription = stringResource(description))
                }
            }
        },
        modifier =
            Modifier
                .onFocusChanged { passwordFocused = it.isFocused }
                .focusRequester(focusTargets.password.focusRequester)
                .bringIntoViewRequester(focusTargets.password.bringIntoViewRequester),
    )
}

@Composable
private fun AdvancedWifiOptions(
    isHiddenNetwork: Boolean,
    onHiddenNetworkChanged: (Boolean) -> Unit,
    securityType: WifiQrGenerator.SecurityType,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    securityDropdownExpanded: Boolean,
    onSecurityDropdownExpandedChange: (Boolean) -> Unit,
    onSecurityTypeChanged: (WifiQrGenerator.SecurityType) -> Unit,
) {
    val expandedLabel = stringResource(R.string.state_expanded)
    val collapsedLabel = stringResource(R.string.state_collapsed)
    val scope = rememberCoroutineScope()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    NeonButton(
        onClick = {
            onExpandedChange(!expanded)
            if (!expanded) {
                scope.launch {
                    // The options are there one frame later. Without this they open behind the button bar.
                    withFrameNanos {}
                    withFrameNanos {}
                    bringIntoViewRequester.bringIntoView()
                }
            }
        },
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics {
                    stateDescription = if (expanded) expandedLabel else collapsedLabel
                },
        style = NeonButtonStyle.TERTIARY,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.label_advanced_wifi_options))
            Text(
                stringResource(
                    if (isHiddenNetwork) R.string.wifi_options_hidden else R.string.wifi_options_not_hidden,
                    stringResource(securityType.displayLabelResource()),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
        )
    }

    if (expanded) {
        Column(
            modifier = Modifier.bringIntoViewRequester(bringIntoViewRequester),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AdvancedWifiOptionsSection(
                isHiddenNetwork = isHiddenNetwork,
                onHiddenNetworkChanged = onHiddenNetworkChanged,
                securityType = securityType,
                securityDropdownExpanded = securityDropdownExpanded,
                onSecurityDropdownExpandedChange = onSecurityDropdownExpandedChange,
                onSecurityTypeChanged = onSecurityTypeChanged,
            )
        }
    }
}

@Composable
private fun AdvancedWifiOptionsSection(
    isHiddenNetwork: Boolean,
    onHiddenNetworkChanged: (Boolean) -> Unit,
    securityType: WifiQrGenerator.SecurityType,
    securityDropdownExpanded: Boolean,
    onSecurityDropdownExpandedChange: (Boolean) -> Unit,
    onSecurityTypeChanged: (WifiQrGenerator.SecurityType) -> Unit,
) {
    SecurityTypeSelector(
        securityType = securityType,
        expanded = securityDropdownExpanded,
        onExpandedChange = onSecurityDropdownExpandedChange,
        onSecurityTypeChanged = onSecurityTypeChanged,
    )
    Text(
        stringResource(R.string.wifi_security_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    NetworkOptionToggle(
        value = isHiddenNetwork,
        onValueChange = onHiddenNetworkChanged,
        labelResource = R.string.label_hidden_network,
    )
}

@Composable
private fun NetworkOptionToggle(
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    @StringRes labelResource: Int,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(
                    value = value,
                    onValueChange = onValueChange,
                    role = Role.Checkbox,
                ).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = value,
            onCheckedChange = null,
            colors =
                CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.secondary,
                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
        )
        Text(
            text = stringResource(labelResource),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun SecurityTypeSelector(
    securityType: WifiQrGenerator.SecurityType,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSecurityTypeChanged: (WifiQrGenerator.SecurityType) -> Unit,
) {
    NeonDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        selectedText = stringResource(securityType.displayLabelResource()),
        label = { Text(stringResource(R.string.label_wifi_security)) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        listOf(
            WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL,
            WifiQrGenerator.SecurityType.WPA3_SAE,
            WifiQrGenerator.SecurityType.OPEN,
        ).forEach { option ->
            DropdownMenuItem(
                text = { Text(stringResource(option.displayLabelResource())) },
                trailingIcon =
                    if (option == securityType) {
                        ({ Icon(Icons.Filled.Check, contentDescription = null) })
                    } else {
                        null
                    },
                modifier = Modifier.semantics { selected = option == securityType },
                onClick = {
                    onSecurityTypeChanged(option)
                    onExpandedChange(false)
                },
            )
        }
    }
}

@Composable
private fun IntakeFieldLabel(
    @StringRes labelResource: Int,
    required: Boolean,
) {
    val label = stringResource(labelResource)
    val requiredDescription = stringResource(R.string.intake_required)
    Text(
        text = if (required) stringResource(R.string.intake_required_label, label) else label,
        modifier =
            Modifier.semantics {
                if (required) stateDescription = requiredDescription
            },
    )
}

@Composable
private fun AccountNumberField(
    uiState: CustomerIntakeUiState,
    focusTargets: CustomerFormFocusTargets,
    onAccountNumberChanged: (String) -> Unit,
    onPasted: () -> Unit,
    required: Boolean,
) {
    // Another template may be chosen after the error, one that does not need the number. The same for the password.
    val error = uiState.accountNumberError.takeIf { required }
    NeonOutlinedField(
        value = uiState.accountNumber,
        onValueChange = onAccountNumberChanged,
        onPasted = onPasted,
        label = { IntakeFieldLabel(R.string.label_account_number, required = required) },
        errorText = error,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { focusTargets.ssid.focusRequester.requestFocus() }),
        modifier =
            Modifier
                .focusRequester(focusTargets.accountNumber.focusRequester)
                .bringIntoViewRequester(focusTargets.accountNumber.bringIntoViewRequester),
    )
}
