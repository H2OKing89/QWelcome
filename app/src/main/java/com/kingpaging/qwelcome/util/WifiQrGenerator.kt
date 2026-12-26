package com.kingpaging.qwelcome.util

import androidx.annotation.StringRes
import com.kingpaging.qwelcome.R

/**
 * Generates Wi-Fi QR code strings in the standard WIFI: URI format.
 *
 * The generated string can be encoded into a QR code that, when scanned,
 * allows devices to automatically connect to the Wi-Fi network.
 */
object WifiQrGenerator {
    enum class SecurityType(
        val qrValue: String,
    ) {
        OPEN("nopass"),
        WPA3_SAE("SAE"),

        // The same code is right for a router set to WPA2 only or WPA/WPA2, so those have no entry of their own.
        WPA2_WPA3_PERSONAL("WPA"),
    }

    val DEFAULT_SECURITY_TYPE: SecurityType = SecurityType.WPA2_WPA3_PERSONAL

    /** Minimum password length for WPA/WPA2 (8 characters) */
    const val MIN_PASSWORD_LENGTH = WIFI_MIN_PASSWORD_LENGTH

    /** Maximum password length for WPA/WPA2 (63 characters for passphrase) */
    const val MAX_PASSWORD_LENGTH = WIFI_MAX_PASSWORD_LENGTH

    /**
     * Maximum SSID length in bytes (per IEEE 802.11 specification).
     * Note: UTF-8 encoded SSIDs with multi-byte characters may have fewer
     * visible characters than this limit.
     */
    const val MAX_SSID_LENGTH_BYTES = WIFI_MAX_SSID_LENGTH_BYTES

    /**
     * Validates a Wi-Fi password according to WPA/WPA2 requirements.
     *
     * WPA/WPA2 passwords must be:
     * - At least 8 characters long
     * - No more than 63 characters (for passphrase mode)
     * - Can be purely numeric (e.g., "12345678")
     * - Can contain any printable ASCII characters, so no line break or tab
     *
     * @param password The password to validate
     * @return A [ValidationResult] indicating success or failure with string resource ID
     */
    fun validatePassword(password: String): ValidationResult =
        when {
            password.isBlank() -> ValidationResult.Error(R.string.error_password_empty)
            password.hasLineBreak() -> ValidationResult.Error(R.string.error_wifi_more_than_one_line)
            WifiValidationRules.isPasswordTooShort(
                password,
            ) -> ValidationResult.Error(R.string.error_password_too_short)
            WifiValidationRules.isPasswordTooLong(password) -> ValidationResult.Error(R.string.error_password_too_long)
            else -> ValidationResult.Success
        }

    /**
     * Validates an SSID (network name).
     *
     * Per IEEE 802.11, SSIDs are limited to 32 bytes. This validation checks
     * the UTF-8 encoded byte length, not character count, to properly handle
     * multi-byte characters (e.g., emoji, CJK characters). A line break or tab comes from pasted text.
     *
     * @param ssid The SSID to validate
     * @return A [ValidationResult] indicating success or failure with string resource ID
     */
    fun validateSsid(ssid: String): ValidationResult =
        when {
            ssid.isBlank() -> ValidationResult.Error(R.string.error_ssid_empty)
            ssid.hasLineBreak() -> ValidationResult.Error(R.string.error_wifi_more_than_one_line)
            WifiValidationRules.isSsidTooLong(ssid) ->
                ValidationResult.Error(R.string.error_ssid_too_long)
            else -> ValidationResult.Success
        }

    /**
     * Generates a string formatted for Wi-Fi QR codes.
     * Open networks omit the password; PSK/transition networks use WPA and WPA3-only uses SAE.
     *
     * Special characters must be escaped in order: \ first, then ; , : and "
     *
     * Format: WIFI:T:<security>;S:<ssid>;P:<password>;[H:true;];
     *
     * @param ssid The network name (will be escaped)
     * @param password The network password (will be escaped)
     * @return The Wi-Fi URI string for QR code encoding
     * @throws IllegalArgumentException if ssid or password are invalid
     */
    fun generateWifiString(
        ssid: String,
        password: String,
        securityType: SecurityType = DEFAULT_SECURITY_TYPE,
        isHidden: Boolean = false,
    ): String {
        if (securityType == SecurityType.OPEN) return generateOpenNetworkString(ssid, isHidden)
        // Validate inputs - throw with generic message since we don't have context for string resolution
        validateSsid(ssid).let {
            if (it is ValidationResult.Error) throw IllegalArgumentException("Invalid SSID")
        }
        validatePassword(password).let {
            if (it is ValidationResult.Error) throw IllegalArgumentException("Invalid password")
        }

        val escapedSsid = escapeWifiString(ssid)
        val escapedPassword = escapeWifiString(password)
        return buildString {
            append("WIFI:T:${securityType.qrValue};S:$escapedSsid;P:$escapedPassword;")
            if (isHidden) append("H:true;")
            append(';')
        }
    }

    /**
     * Generates a Wi-Fi QR string for open networks (no password required).
     *
     * Format: WIFI:T:nopass;S:<ssid>;;
     *
     * @param ssid The network name (will be escaped)
     * @return The Wi-Fi URI string for QR code encoding
     * @throws IllegalArgumentException if ssid is invalid
     */
    fun generateOpenNetworkString(
        ssid: String,
        isHidden: Boolean = false,
    ): String {
        validateSsid(ssid).let {
            if (it is ValidationResult.Error) throw IllegalArgumentException("Invalid SSID")
        }

        val escapedSsid = escapeWifiString(ssid)
        return buildString {
            append("WIFI:T:nopass;S:$escapedSsid;")
            if (isHidden) append("H:true;")
            append(';')
        }
    }

    /**
     * Generates a Wi-Fi string without validation (for cases where validation
     * has already been performed elsewhere).
     */
    internal fun generateWifiStringUnchecked(
        ssid: String,
        password: String,
    ): String {
        val escapedSsid = escapeWifiString(ssid)
        val escapedPassword = escapeWifiString(password)
        return "WIFI:T:WPA;S:$escapedSsid;P:$escapedPassword;;"
    }

    /**
     * Escapes special characters in Wi-Fi QR code strings.
     *
     * Per the Wi-Fi QR code specification, the following characters must be escaped:
     * - Backslash (\) -> \\
     * - Semicolon (;) -> \;
     * - Comma (,) -> \,
     * - Colon (:) -> \:, without it some scanner apps read a wrong password
     * - Double quote (") -> \"
     *
     * Order matters: escape backslash first to avoid double-escaping.
     */
    private fun escapeWifiString(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
            .replace("\"", "\\\"")

    /**
     * Result of validating Wi-Fi credentials.
     *
     * Use [Error.messageResId] with `context.getString()` to get the localized error message.
     */
    sealed class ValidationResult {
        object Success : ValidationResult()

        /**
         * Validation failed with an error.
         * @param messageResId String resource ID for the localized error message.
         *                     Use `context.getString(messageResId)` to resolve.
         */
        data class Error(
            @param:StringRes val messageResId: Int,
        ) : ValidationResult()
    }
}
