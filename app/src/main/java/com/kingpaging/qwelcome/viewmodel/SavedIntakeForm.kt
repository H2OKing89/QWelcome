package com.kingpaging.qwelcome.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.util.WifiQrGenerator

private const val KEY_LAST_ACTIVITY = "intakeLastActivity"
private const val KEY_NAME = "intakeName"
private const val KEY_PHONE = "intakePhone"
private const val KEY_ACCOUNT_NUMBER = "intakeAccountNumber"
private const val KEY_SSID = "intakeSsid"
private const val KEY_PASSWORD = "intakePassword"
private const val KEY_PASSWORD_VISIBLE = "intakePasswordVisible"
private const val KEY_SECURITY_TYPE = "intakeSecurityType"
private const val KEY_HIDDEN_NETWORK = "intakeHiddenNetwork"
private const val KEY_CLEARED_FOR_PRIVACY = "intakeClearedForPrivacy"

/**
 * Keeps the intake form in Android's temporary memory, so it is still there after Android closed the
 * app in the background. Nothing is written to the app's files.
 *
 * Values are only ever overwritten, never removed. After a rotation AndroidX still holds the copy it
 * saved before, and hands that copy to Android again if this handle is empty. Removing the values
 * would bring the previous customer back.
 */
internal class SavedIntakeForm(
    private val handle: SavedStateHandle,
) {
    /** When the form was last used, or null when nothing happened since it was emptied. */
    val lastActivityAt: Long?
        get() = handle[KEY_LAST_ACTIVITY]

    /** The form as it was typed. Error messages are not saved, and the QR sheet stays closed. */
    fun read(): CustomerIntakeUiState {
        val empty = CustomerIntakeUiState()
        val securityType: String? = handle[KEY_SECURITY_TYPE]
        return CustomerIntakeUiState(
            customerName = handle[KEY_NAME] ?: empty.customerName,
            customerPhone = handle[KEY_PHONE] ?: empty.customerPhone,
            accountNumber = handle[KEY_ACCOUNT_NUMBER] ?: empty.accountNumber,
            ssid = handle[KEY_SSID] ?: empty.ssid,
            password = handle[KEY_PASSWORD] ?: empty.password,
            isPasswordVisible = handle[KEY_PASSWORD_VISIBLE] ?: empty.isPasswordVisible,
            securityType =
                WifiQrGenerator.SecurityType.entries.find { it.name == securityType }
                    ?: empty.securityType,
            isHiddenNetwork = handle[KEY_HIDDEN_NETWORK] ?: empty.isHiddenNetwork,
            clearedForPrivacy = handle[KEY_CLEARED_FOR_PRIVACY] ?: empty.clearedForPrivacy,
        )
    }

    /** Saves the whole form. Whatever was entered comes with the time that decides how long it may stay. */
    fun write(
        form: CustomerIntakeUiState,
        lastActivityAt: Long?,
    ) {
        handle[KEY_LAST_ACTIVITY] = lastActivityAt
        handle[KEY_NAME] = form.customerName
        handle[KEY_PHONE] = form.customerPhone
        handle[KEY_ACCOUNT_NUMBER] = form.accountNumber
        handle[KEY_SSID] = form.ssid
        handle[KEY_PASSWORD] = form.password
        handle[KEY_PASSWORD_VISIBLE] = form.isPasswordVisible
        handle[KEY_SECURITY_TYPE] = form.securityType.name
        handle[KEY_HIDDEN_NETWORK] = form.isHiddenNetwork
        handle[KEY_CLEARED_FOR_PRIVACY] = form.clearedForPrivacy
    }
}
