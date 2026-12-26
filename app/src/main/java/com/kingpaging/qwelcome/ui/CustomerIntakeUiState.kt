package com.kingpaging.qwelcome.ui

import com.kingpaging.qwelcome.data.CustomerData
import com.kingpaging.qwelcome.util.PhoneUtils
import com.kingpaging.qwelcome.util.StringUtils
import com.kingpaging.qwelcome.util.WifiQrGenerator
import com.kingpaging.qwelcome.util.hasHiddenCharacter

/** The text fields of the form, from top to bottom. */
enum class IntakeField { CUSTOMER_NAME, CUSTOMER_PHONE, ACCOUNT_NUMBER, SSID, PASSWORD }

/**
 * UI state for the Customer Intake form.
 *
 * This class represents the current state of the form including user input
 * and validation error messages. It is distinct from [CustomerData] which
 * represents validated, ready-to-use customer information.
 *
 * Use [toCustomerData] to convert validated UI state to a CustomerData instance.
 * Use [isValid] to check if the form is ready for submission.
 */
data class CustomerIntakeUiState(
    val customerName: String = "",
    val customerNameError: String? = null,
    val customerPhone: String = "",
    val customerPhoneError: String? = null,
    val ssid: String = "",
    val ssidError: String? = null,
    val password: String = "",
    val passwordError: String? = null,
    /** Shown by default: a mistyped password goes into both the message and the QR sign. */
    val isPasswordVisible: Boolean = true,
    val accountNumber: String = "",
    val accountNumberError: String? = null,
    val securityType: WifiQrGenerator.SecurityType = WifiQrGenerator.DEFAULT_SECURITY_TYPE,
    val isHiddenNetwork: Boolean = false,
    /** Whether the QR code bottom sheet is currently shown */
    val showQrSheet: Boolean = false,
    /** The QR code was asked for without a password, so its error shows even if the message needs none. */
    val passwordNeededForQr: Boolean = false,
    /** True after the privacy limit emptied the form, until the next detail is typed. */
    val clearedForPrivacy: Boolean = false,
) {
    /** Security selection is the single source of truth for password requirements. */
    val isOpenNetwork: Boolean
        get() = securityType == WifiQrGenerator.SecurityType.OPEN

    /** True when the WiFi fields are valid enough to generate a QR code. */
    val qrEnabled: Boolean
        get() =
            WifiQrGenerator.validateSsid(ssid) is WifiQrGenerator.ValidationResult.Success &&
                (
                    isOpenNetwork ||
                        WifiQrGenerator.validatePassword(password) is WifiQrGenerator.ValidationResult.Success
                )

    /**
     * Returns true if all form fields pass validation (no errors present).
     *
     * Note: This only checks if error fields are null - it does NOT perform
     * validation itself. Call validation methods first to populate error fields,
     * then check this property to determine if submission should proceed.
     *
     * For open networks, password errors are ignored since passwords aren't required.
     */
    val isValid: Boolean
        get() =
            customerNameError == null &&
                customerPhoneError == null &&
                ssidError == null &&
                (isOpenNetwork || passwordError == null) &&
                accountNumberError == null

    val hasCustomerData: Boolean
        get() =
            customerName.isNotBlank() ||
                customerPhone.isNotBlank() ||
                ssid.isNotBlank() ||
                password.isNotBlank() ||
                accountNumber.isNotBlank()

    /**
     * A space at either end is legal in a network name or password, so it is kept as typed,
     * but it is almost always a typing slip that stops the customer from connecting.
     */
    val ssidHasOuterSpace: Boolean
        get() = ssid != ssid.trim()

    val passwordHasOuterSpace: Boolean
        get() = !isOpenNetwork && password != password.trim()

    /** Kept as well, but the message and the QR code then hold something other than what the field shows. */
    val ssidHasHiddenCharacter: Boolean
        get() = ssid.hasHiddenCharacter()

    val passwordHasHiddenCharacter: Boolean
        get() = !isOpenNetwork && password.hasHiddenCharacter()

    /** How many of the ten digits are there while the number is still being typed, otherwise null. */
    val unfinishedPhoneDigits: Int?
        get() =
            PhoneUtils
                .nationalDigits(customerPhone)
                .length
                .takeIf { customerPhoneError == null && it in 1 until PhoneUtils.NATIONAL_DIGITS }

    /**
     * Where the cursor goes after a whole value landed in [pasted]: the next empty field, and after the
     * last one the first empty field from the top. Null means it stays, because every field is filled or
     * because the pasted value needs a look.
     */
    fun fieldToFillAfter(pasted: IntakeField): IntakeField? {
        if (!looksComplete(pasted)) return null
        val fields = IntakeField.entries
        return (fields.drop(pasted.ordinal + 1) + fields.take(pasted.ordinal)).firstOrNull { field ->
            valueOf(field).isBlank() && !(field == IntakeField.PASSWORD && isOpenNetwork)
        }
    }

    private fun looksComplete(field: IntakeField): Boolean {
        val value = valueOf(field)
        if (value.isBlank()) return false
        return when (field) {
            IntakeField.CUSTOMER_NAME -> customerNameError == null && !value.isSuggestedWord()
            IntakeField.CUSTOMER_PHONE -> PhoneUtils.isValid(value)
            IntakeField.ACCOUNT_NUMBER -> accountNumberError == null && value.trim().length >= MIN_ACCOUNT_NUMBER_LENGTH
            IntakeField.SSID -> ssidError == null && !ssidHasOuterSpace && !ssidHasHiddenCharacter
            // In a password field, keyboards hand over a swiped word in the same way as a pasted text.
            IntakeField.PASSWORD ->
                WifiQrGenerator.validatePassword(value) is WifiQrGenerator.ValidationResult.Success &&
                    !passwordHasOuterSpace &&
                    !passwordHasHiddenCharacter &&
                    !value.all(Char::isLetter)
        }
    }

    private fun valueOf(field: IntakeField): String =
        when (field) {
            IntakeField.CUSTOMER_NAME -> customerName
            IntakeField.CUSTOMER_PHONE -> customerPhone
            IntakeField.ACCOUNT_NUMBER -> accountNumber
            IntakeField.SSID -> ssid
            IntakeField.PASSWORD -> password
        }

    /**
     * Converts the UI state to a [CustomerData] instance.
     *
     * This mapper function bridges the UI layer (CustomerIntakeUiState) and
     * the data layer (CustomerData), converting all-caps customer names to title
     * case while preserving explicitly entered mixed-case spelling. Spaces around the
     * name and account number are dropped; Wi-Fi credentials are passed on exactly as typed.
     *
     * Note: This should only be called after validation has passed, as it does
     * not perform any validation itself.
     *
     * @return A CustomerData instance with the current form values
     */
    fun toCustomerData(): CustomerData {
        val name = customerName.trim()
        return CustomerData(
            customerName =
                if (name.any(Char::isUpperCase) && name.none(Char::isLowerCase)) {
                    StringUtils.toTitleCase(name)
                } else {
                    name
                },
            customerPhone = customerPhone,
            ssid = ssid,
            // An open network keeps the typed password on the form, but it must not leave with the message.
            password = if (isOpenNetwork) "" else password,
            accountNumber = accountNumber.trim(),
            isOpenNetwork = isOpenNetwork,
        )
    }
}

private const val MIN_ACCOUNT_NUMBER_LENGTH = 4

/** Keyboards put a space behind a word that is picked from their suggestions, ready for the next word. */
private fun String.isSuggestedWord(): Boolean = endsWith(' ') && ' ' !in trim()
