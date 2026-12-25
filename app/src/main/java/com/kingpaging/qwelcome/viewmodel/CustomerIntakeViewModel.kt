package com.kingpaging.qwelcome.viewmodel

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.navigation.Navigator
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.util.PhoneUtils
import com.kingpaging.qwelcome.util.ResourceProvider
import com.kingpaging.qwelcome.util.SystemTimeProvider
import com.kingpaging.qwelcome.util.TimeProvider
import com.kingpaging.qwelcome.util.WifiQrGenerator
import com.kingpaging.qwelcome.util.WifiValidationRules
import com.kingpaging.qwelcome.util.hasLineBreak
import com.kingpaging.qwelcome.util.onOneLine
import com.kingpaging.qwelcome.util.withoutOuterLineBreaks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/** One-shot UI events emitted by the ViewModel */
sealed class UiEvent {
    data class ShowToast(
        val message: String,
    ) : UiEvent()

    /** Emitted when message is successfully copied to clipboard - triggers visual feedback */
    data object CopySuccess : UiEvent()

    /** The message in use would reach the customer with a gap or program code, so nothing was sent. */
    data class TemplateBlocked(
        val template: Template,
        val problems: TemplateProblems,
    ) : UiEvent()

    /** Emitted when user action is blocked by validation or other issue */
    data object ValidationFailed : UiEvent()

    /** Emitted when an action fails after button press */
    data object ActionFailed : UiEvent()
}

/** Actions that open another app, where a double tap would open it twice. */
private enum class Handoff { SMS, SHARE }

/** When a handoff last happened and what it was made from. Holds no customer details. */
private data class HandoffStamp(
    val atMillis: Long,
    val formRevision: Int,
    val templateContent: String,
)

class CustomerIntakeViewModel(
    savedStateHandle: SavedStateHandle,
    private val settingsStore: SettingsStore,
    private val resourceProvider: ResourceProvider,
    private val timeProvider: TimeProvider = SystemTimeProvider(),
    private val enableForegroundInactivityTimer: Boolean = true,
) : ViewModel() {
    companion object {
        // The note on the form (intake_privacy_note_rule) names this number too.
        private const val AUTO_CLEAR_TIMEOUT_MINUTES = 10
        private const val AUTO_CLEAR_TIMEOUT_MS = AUTO_CLEAR_TIMEOUT_MINUTES * 60 * 1000L

        // A customer may take a while to scan the code, and nobody types meanwhile.
        private const val OPEN_QR_TIMEOUT_MS = 30 * 60 * 1000L
        private const val REPEAT_TAP_WINDOW_MS = 2000L

        // Longer than any valid phone number, network name or password, so their messages about length
        // still appear. A name or account number is just cut. Android gets the saved form in one
        // message, and an endless paste would close the app.
        private const val MAX_FIELD_LENGTH = 256

        // Names the app, because New customer finds its own message on the clipboard by this label.
        private const val MESSAGE_CLIP_LABEL = "Hello by QKing customer message"

        // Regex for stripping non-digits from phone numbers - reused to avoid allocation
        private val NON_DIGIT_REGEX = Regex("\\D")

        /**
         * Validates a US phone number following NANP rules.
         * @param phone The phone number string (may contain formatting characters)
         * @param progressiveMode If true, returns progressive typing feedback (e.g., "7/10 digits").
         *                        If false, returns short generic error suitable for submit validation.
         * @param resourceProvider Provider to access string resources for error messages.
         * @return Error message string, or null if valid.
         */
        fun validatePhoneNumber(
            phone: String,
            progressiveMode: Boolean,
            resourceProvider: ResourceProvider,
        ): String? {
            val digits = phone.replace(NON_DIGIT_REGEX, "")
            val invalidPhoneError = resourceProvider.getString(R.string.error_phone_invalid)
            return when {
                phone.isEmpty() -> null // Don't show error for empty (handled at submit)
                digits.length < 10 -> {
                    if (progressiveMode) {
                        resourceProvider.getString(R.string.error_phone_partial, digits.length)
                    } else {
                        invalidPhoneError
                    }
                }
                digits.length == 10 || digits.length == 11 -> {
                    validateNanpRules(digits, progressiveMode, invalidPhoneError, resourceProvider)
                }
                else -> {
                    // digits.length > 11
                    if (progressiveMode) {
                        resourceProvider.getString(R.string.error_phone_too_many_digits, digits.length)
                    } else {
                        invalidPhoneError
                    }
                }
            }
        }

        /**
         * Validates NANP-specific rules for 10 or 11 digit phone numbers.
         * Extracted to reduce cognitive complexity of validatePhoneNumber.
         */
        private fun validateNanpRules(
            digits: String,
            progressiveMode: Boolean,
            invalidPhoneError: String,
            resourceProvider: ResourceProvider,
        ): String? {
            // Check NANP rules: area code and exchange must start with 2-9
            val areaStart = if (digits.length == 11) 1 else 0
            val areaCode = digits.substring(areaStart, areaStart + 3)
            val exchange = digits.substring(areaStart + 3, areaStart + 6)
            return when {
                digits.length == 11 && digits[0] != '1' -> {
                    if (progressiveMode) {
                        resourceProvider.getString(R.string.error_phone_us_start)
                    } else {
                        invalidPhoneError
                    }
                }
                areaCode[0] !in '2'..'9' -> {
                    if (progressiveMode) {
                        resourceProvider.getString(R.string.error_phone_area_code, areaCode[0])
                    } else {
                        invalidPhoneError
                    }
                }
                exchange[0] !in '2'..'9' -> {
                    if (progressiveMode) {
                        resourceProvider.getString(R.string.error_phone_exchange, exchange[0])
                    } else {
                        invalidPhoneError
                    }
                }
                else -> null // Valid!
            }
        }
    }

    private val savedForm = SavedIntakeForm(savedStateHandle)

    private val _uiState = MutableStateFlow(CustomerIntakeUiState())
    val uiState: StateFlow<CustomerIntakeUiState> = _uiState.asStateFlow()

    /** Goes up each time the form is emptied. A text field remembers what was typed, so each form needs new ones. */
    private val _formNumber = MutableStateFlow(0)
    val formNumber: StateFlow<Int> = _formNumber.asStateFlow()

    // One-shot UI events (Toasts, navigation, etc.)
    private val _uiEvent = MutableSharedFlow<UiEvent>()
    val uiEvent: SharedFlow<UiEvent> = _uiEvent.asSharedFlow()

    private val lastHandoffs = mutableMapOf<Handoff, HandoffStamp>()

    /** Goes up with every change to the form, so a tap can tell whether it repeats the one before. */
    private var formRevision = 0
    private var inactivityJob: Job? = null
    private var clearedFormState: CustomerIntakeUiState? = null
    private var clearedFormToken: Long? = null
    private var nextClearedFormToken = 0L

    init {
        // Android may have closed the app in the background. Reading the form back is not activity, so
        // the 10 minutes keep running, and details past them are gone before anything is drawn.
        val form = savedForm.read()
        _uiState.value =
            form.copy(
                customerPhoneError = livePhoneError(form.customerPhone),
                ssidError = liveSsidError(form.ssid),
                passwordError = livePasswordError(form.password),
            )
        checkInactivityTimeout()
    }

    /**
     * Wraps [MutableStateFlow.update] with an automatic guard:
     * if the resulting state has [CustomerIntakeUiState.showQrSheet] true
     * but [CustomerIntakeUiState.qrEnabled] false, the sheet flag is cleared.
     */
    private inline fun updateState(transform: (CustomerIntakeUiState) -> CustomerIntakeUiState) {
        _uiState.update { current ->
            val next = transform(current)
            if (next.showQrSheet && !next.qrEnabled) next.copy(showQrSheet = false) else next
        }
    }

    /** Closing the QR code is activity too, so the form then stays for the normal 10 minutes. */
    fun setShowQrSheet(show: Boolean) {
        updateState { it.copy(showQrSheet = show) }
        recordUserActivity()
    }

    /** The timer keeps running: a paused app can still be in view, for example in split screen. */
    fun onPause() = dropClearedForm()

    fun onResume() {
        // Back from the other app, so the next tap is a new request and not a double tap.
        lastHandoffs.clear()
        checkInactivityTimeout()
    }

    /**
     * Starts the next customer, and takes a copied message of the last one off the clipboard, where it
     * could be pasted to the wrong person. The privacy limit cannot do that: Android keeps the
     * clipboard from apps in the background. Returns the token for [undoClearForm].
     */
    fun onNewCustomerClicked(navigator: Navigator): Long? {
        navigator.clearFromClipboard(MESSAGE_CLIP_LABEL)
        return clearFormWithUndo()
    }

    /**
     * Clears the form and keeps one copy for [undoClearForm].
     *
     * Returns null when there was nothing to clear. An earlier copy then stays available, so a
     * second tap on New customer cannot throw away the details the first tap cleared.
     */
    fun clearFormWithUndo(): Long? {
        val clearedForm = _uiState.value.takeIf { it.hasCustomerData }
        startEmptyForm(clearedForPrivacy = false)
        if (clearedForm == null) return null
        val token = ++nextClearedFormToken
        clearedFormState = clearedForm
        clearedFormToken = token
        return token
    }

    fun discardClearFormUndo(token: Long) {
        if (clearedFormToken == token) dropClearedForm()
    }

    private fun dropClearedForm() {
        clearedFormState = null
        clearedFormToken = null
    }

    fun undoClearForm(token: Long): Boolean {
        val state = clearedFormState
        if (clearedFormToken != token || state == null) return false
        dropClearedForm()
        // A password hidden since then stays hidden.
        val isPasswordVisible = state.isPasswordVisible && _uiState.value.isPasswordVisible
        _uiState.value = state.copy(showQrSheet = false, isPasswordVisible = isPasswordVisible)
        recordUserActivity()
        return true
    }

    private fun startEmptyForm(clearedForPrivacy: Boolean) {
        inactivityJob?.cancel()
        inactivityJob = null
        formRevision++
        val emptyForm = CustomerIntakeUiState(clearedForPrivacy = clearedForPrivacy)
        _uiState.value = emptyForm
        _formNumber.update { it + 1 }
        savedForm.write(emptyForm, lastActivityAt = null)
    }

    fun onCustomerNameChanged(name: String) {
        val value = name.onOneLine().take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(customerName = value, customerNameError = null) }
        onFormEdited()
    }

    fun onCustomerPhoneChanged(phone: String) {
        val value = phone.onOneLine().take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(customerPhone = value, customerPhoneError = livePhoneError(value)) }
        onFormEdited()
    }

    fun onSsidChanged(ssid: String) {
        val value = ssid.withoutOuterLineBreaks().take(MAX_FIELD_LENGTH)
        updateState { it.copy(ssid = value, ssidError = liveSsidError(value)) }
        onFormEdited()
    }

    fun onPasswordChanged(password: String) {
        val value = password.withoutOuterLineBreaks().take(MAX_FIELD_LENGTH)
        updateState { it.copy(password = value, passwordError = livePasswordError(value)) }
        onFormEdited()
    }

    /** The eye button is not an edit, but the choice to hide the password has to be saved as well. */
    fun onPasswordVisibilityToggled() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
        recordUserActivity()
    }

    fun onAccountNumberChanged(accountNumber: String) {
        val value = accountNumber.onOneLine().take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(accountNumber = value, accountNumberError = null) }
        onFormEdited()
    }

    // Messages shown while typing. An empty field is only pointed out when the message is sent.

    private fun livePhoneError(phone: String): String? =
        validatePhoneNumber(phone, progressiveMode = true, resourceProvider)

    /** WiFi spec: max 32 bytes UTF-8. */
    private fun liveSsidError(ssid: String): String? =
        if (ssid.isEmpty()) null else getWifiErrorMessage(WifiQrGenerator.validateSsid(ssid))

    /** WPA/WPA2: 8-63 characters. */
    private fun livePasswordError(password: String): String? =
        when {
            password.isEmpty() -> null
            WifiValidationRules.isPasswordTooShort(password) && !password.hasLineBreak() ->
                resourceProvider.getString(R.string.error_password_partial, password.length)
            else -> getWifiErrorMessage(WifiQrGenerator.validatePassword(password))
        }

    /**
     * Toggles open network mode. When enabled, password validation is skipped
     * and the password field is cleared/disabled (for guest networks without passwords).
     */
    fun onOpenNetworkChanged(isOpen: Boolean) {
        val securityType =
            when {
                isOpen -> WifiQrGenerator.SecurityType.OPEN
                _uiState.value.isOpenNetwork -> WifiQrGenerator.DEFAULT_SECURITY_TYPE
                else -> _uiState.value.securityType
            }
        onSecurityTypeChanged(securityType)
    }

    fun onSecurityTypeChanged(securityType: WifiQrGenerator.SecurityType) {
        val isOpen = securityType == WifiQrGenerator.SecurityType.OPEN
        updateState { state ->
            state.copy(
                securityType = securityType,
                password = if (isOpen) "" else state.password,
                passwordError = if (isOpen) null else state.passwordError,
            )
        }
        onFormEdited()
    }

    fun onHiddenNetworkChanged(isHidden: Boolean) {
        updateState { it.copy(isHiddenNetwork = isHidden) }
        onFormEdited()
    }

    /** An edited form is a new message, so the next tap must act on it instead of counting as a repeat. */
    private fun onFormEdited() {
        formRevision++
        recordUserActivity()
    }

    /** Saves the form as it is now, and starts the time limit again. */
    fun recordUserActivity() {
        val hasDetails = _uiState.value.hasCustomerData
        if (hasDetails) {
            // Once the next customer has details, Undo must never be able to replace them. An empty
            // form keeps the copy, because it is also empty right after New customer.
            dropClearedForm()
            _uiState.update { it.copy(clearedForPrivacy = false) }
        }
        // An empty form gets the time too, or its Wi-Fi options would wait for the next customer.
        savedForm.write(_uiState.value, lastActivityAt = timeProvider.elapsedRealtime())
        if (hasDetails) scheduleInactivityClear(inactivityLimit()) else inactivityJob?.cancel()
    }

    private fun inactivityLimit(): Long = if (_uiState.value.showQrSheet) OPEN_QR_TIMEOUT_MS else AUTO_CLEAR_TIMEOUT_MS

    private fun scheduleInactivityClear(delayMillis: Long) {
        inactivityJob?.cancel()
        if (!enableForegroundInactivityTimer) return
        inactivityJob =
            viewModelScope.launch {
                delay(delayMillis)
                checkInactivityTimeout()
            }
    }

    /**
     * Empties the form when the time limit is over, and otherwise waits for the rest of it. Without
     * customer details nothing waits: options alone must not change back while someone looks at them.
     */
    internal fun checkInactivityTimeout() {
        val lastActivityAt = savedForm.lastActivityAt ?: return
        val form = _uiState.value
        val limit = inactivityLimit()
        val elapsed = timeProvider.elapsedRealtime() - lastActivityAt
        if (elapsed < 0L || elapsed >= limit) {
            dropClearedForm()
            // The note is only for details that were taken away.
            startEmptyForm(clearedForPrivacy = form.hasCustomerData || form.clearedForPrivacy)
        } else if (form.hasCustomerData) {
            scheduleInactivityClear(limit - elapsed)
        }
    }

    /**
     * True when this button already opened the other app moments ago. The first tap has worked, so a
     * repeat is ignored without a message. Editing the form, switching template or coming back to
     * the app starts afresh.
     */
    private fun isRepeatTap(
        handoff: Handoff,
        tappedRevision: Int,
        template: Template,
    ): Boolean {
        val now = timeProvider.elapsedRealtime()
        val last = lastHandoffs[handoff]
        val isRepeat =
            last != null &&
                last.formRevision == tappedRevision &&
                last.templateContent == template.content &&
                now - last.atMillis < REPEAT_TAP_WINDOW_MS
        if (!isRepeat) lastHandoffs[handoff] = HandoffStamp(now, tappedRevision, template.content)
        return isRepeat
    }

    /** Uses one form snapshot for both the SMS recipient and message. */
    fun onSmsClicked(navigator: Navigator) =
        launchMessageAction(Handoff.SMS, requirePhone = true) { form, message ->
            PhoneUtils.normalize(form.customerPhone)?.let { phone ->
                navigator.openSms(phone, message)
            }
        }

    fun onShareClicked(navigator: Navigator) =
        launchMessageAction(Handoff.SHARE, requirePhone = false) { _, message ->
            navigator.shareText(message)
        }

    fun onCopyClicked(navigator: Navigator): Job {
        val tappedFormNumber = _formNumber.value
        return launchMessageAction(handoff = null, requirePhone = false) { _, message ->
            // New customer has cleared the clipboard since the tap, so the last message must not follow.
            if (_formNumber.value != tappedFormNumber) return@launchMessageAction
            if (navigator.copyToClipboard(MESSAGE_CLIP_LABEL, message)) {
                _uiEvent.emit(UiEvent.CopySuccess)
            } else {
                _uiEvent.emit(UiEvent.ActionFailed)
                _uiEvent.emit(UiEvent.ShowToast(resourceProvider.getString(R.string.toast_copy_failed)))
            }
        }
    }

    private fun launchMessageAction(
        handoff: Handoff?,
        requirePhone: Boolean,
        perform: suspend (CustomerIntakeUiState, String) -> Unit,
    ): Job {
        val form = _uiState.value
        val tappedRevision = formRevision
        recordUserActivity()
        return viewModelScope.launch {
            try {
                val template = settingsStore.activeTemplateFlow.first()
                val problems = TemplateProblems.of(template.content)
                if (!problems.isEmpty) {
                    _uiEvent.emit(UiEvent.TemplateBlocked(template, problems))
                    return@launch
                }
                if (!validateInputs(form, requirePhone, template)) {
                    _uiEvent.emit(UiEvent.ValidationFailed)
                    return@launch
                }
                if (handoff != null && isRepeatTap(handoff, tappedRevision, template)) return@launch
                perform(form, generateMessage(template, form))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: IOException) {
                lastHandoffs.remove(handoff)
                Log.e("CustomerIntakeViewModel", "Failed to prepare customer message", exception)
                _uiEvent.emit(UiEvent.ActionFailed)
                _uiEvent.emit(UiEvent.ShowToast(resourceProvider.getString(R.string.error_message_action_failed)))
            }
        }
    }

    /** Validates the captured form without replacing newer edits with stale errors. */
    private fun validateInputs(
        currentState: CustomerIntakeUiState,
        requirePhone: Boolean,
        activeTemplate: Template,
    ): Boolean {
        val result = CustomerMessageValidator(resourceProvider).validate(currentState, requirePhone, activeTemplate)
        updateState { state -> if (state == currentState) result.form else state }
        return result.canSubmit
    }

    /**
     * Generates the welcome message from template and current UI state.
     * Uses the {{ tech_signature }} placeholder if present in template.
     * If placeholder is absent, signature is NOT added (user controls placement).
     * @param template The template snapshot resolved by the caller, kept consistent with [validateInputs].
     */
    private suspend fun generateMessage(
        template: Template,
        form: CustomerIntakeUiState,
    ): String {
        val techProfile =
            if (MessageTemplate.usesPlaceholder(template.content, MessageTemplate.KEY_TECH_SIGNATURE)) {
                settingsStore.techProfileFlow.first()
            } else {
                null
            }
        return MessageTemplate.generate(template.content, form.toCustomerData(), techProfile)
    }

    private fun getWifiErrorMessage(result: WifiQrGenerator.ValidationResult): String? =
        when (result) {
            WifiQrGenerator.ValidationResult.Success -> null
            is WifiQrGenerator.ValidationResult.Error -> resourceProvider.getString(result.messageResId)
        }
}
