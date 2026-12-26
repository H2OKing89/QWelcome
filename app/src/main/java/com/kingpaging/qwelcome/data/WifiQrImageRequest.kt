package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.util.WifiQrGenerator

/** One immutable snapshot supplies both the encoded QR and its printed credentials. */
data class WifiQrImageRequest(
    val ssid: String,
    val password: String,
    val isOpenNetwork: Boolean = false,
    val securityType: WifiQrGenerator.SecurityType = WifiQrGenerator.DEFAULT_SECURITY_TYPE,
    val isHiddenNetwork: Boolean = false,
) {
    override fun toString(): String =
        "WifiQrImageRequest(ssid=$ssid, password=<redacted>, " +
            "isOpenNetwork=$isOpenNetwork, securityType=$securityType, isHiddenNetwork=$isHiddenNetwork)"

    // Normalize the legacy open flag so encoding, artwork and accessibility always agree.
    internal val effectiveSecurityType: WifiQrGenerator.SecurityType
        get() = if (isOpenNetwork) WifiQrGenerator.SecurityType.OPEN else securityType

    internal val isOpen: Boolean
        get() = effectiveSecurityType == WifiQrGenerator.SecurityType.OPEN

    /**
     * Goes beside a shared picture, which often arrives on the very phone that should connect. A hidden
     * network is added by hand there, and phones then ask for the security too.
     */
    internal fun shareText(string: (Int, Array<String>) -> String): String =
        when {
            isOpen && isHiddenNetwork -> string(R.string.share_text_wifi_sign_open_hidden, arrayOf(ssid))
            isOpen -> string(R.string.share_text_wifi_sign_open, arrayOf(ssid))
            isHiddenNetwork -> {
                val isWpa3 = effectiveSecurityType == WifiQrGenerator.SecurityType.WPA3_SAE
                val security = if (isWpa3) R.string.security_wpa3_sae else R.string.security_wpa2_wpa3_personal
                string(R.string.share_text_wifi_sign_hidden, arrayOf(ssid, password, string(security, emptyArray())))
            }
            else -> string(R.string.share_text_wifi_sign, arrayOf(ssid, password))
        }

    internal fun payload(): String =
        WifiQrGenerator.generateWifiString(ssid, password, effectiveSecurityType, isHiddenNetwork)
}
