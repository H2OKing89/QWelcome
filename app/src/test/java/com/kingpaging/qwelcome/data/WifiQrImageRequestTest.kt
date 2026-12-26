package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.util.WifiQrGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WifiQrImageRequestTest {
    @Test
    fun `shared text has everything to connect by hand`() {
        val used = mutableListOf<Pair<Int, List<String>>>()
        val collect = { id: Int, details: Array<String> -> "text".also { used += id to details.toList() } }

        WifiQrImageRequest("Example-Home-5G", "fiber-demo-2026").shareText(collect)
        WifiQrImageRequest("Example-Guest", "ignored-password", isOpenNetwork = true).shareText(collect)
        WifiQrImageRequest("Example-IoT", "fiber-demo-2026", isHiddenNetwork = true).shareText(collect)
        WifiQrImageRequest("Example-Guest", "", isOpenNetwork = true, isHiddenNetwork = true).shareText(collect)

        assertEquals(
            listOf(
                R.string.share_text_wifi_sign to listOf("Example-Home-5G", "fiber-demo-2026"),
                R.string.share_text_wifi_sign_open to listOf("Example-Guest"),
                R.string.security_wpa2_wpa3_personal to emptyList(),
                R.string.share_text_wifi_sign_hidden to listOf("Example-IoT", "fiber-demo-2026", "text"),
                R.string.share_text_wifi_sign_open_hidden to listOf("Example-Guest"),
            ),
            used,
        )
    }

    @Test
    fun `toString redacts passwords and retains other request fields for every security mode`() {
        val password = "private-passphrase-123"
        WifiQrGenerator.SecurityType.entries.forEach { securityType ->
            val request =
                WifiQrImageRequest(
                    ssid = "Office",
                    password = password,
                    isOpenNetwork = securityType == WifiQrGenerator.SecurityType.OPEN,
                    securityType = securityType,
                    isHiddenNetwork = true,
                )

            assertFalse(request.toString().contains(password))
            assertEquals(
                "WifiQrImageRequest(ssid=Office, password=<redacted>, " +
                    "isOpenNetwork=${request.isOpenNetwork}, securityType=$securityType, isHiddenNetwork=true)",
                request.toString(),
            )
        }
    }
}
