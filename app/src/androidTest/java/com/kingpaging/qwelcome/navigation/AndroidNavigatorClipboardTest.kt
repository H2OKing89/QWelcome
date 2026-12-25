package com.kingpaging.qwelcome.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val LABEL = "Hello by QKing test message"
private const val MESSAGE = "Hello Jordan Example, your password is fiber-demo-2026"

/** The phone's clipboard also holds what the technician copied from the customer's account in another app. */
@RunWith(AndroidJUnit4::class)
class AndroidNavigatorClipboardTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val navigator = AndroidNavigator(context)

    @Before
    fun setUp() {
        // Android lets only the app in front look at the clipboard.
        composeRule.waitUntil(timeoutMillis = 5_000) { composeRule.activity.hasWindowFocus() }
    }

    @Test
    fun ownMessage_canNoLongerBePasted() {
        navigator.copyToClipboard(LABEL, MESSAGE)
        assertEquals(MESSAGE, textToPaste())

        navigator.clearFromClipboard(LABEL)

        assertNotEquals(MESSAGE, textToPaste())
    }

    @Test
    fun textFromOtherApps_staysOnTheClipboard() {
        // Many apps give no label, and one may have copied the very same text.
        listOf(null, "", "Customer Message", "text").forEach { label ->
            clipboard.setPrimaryClip(ClipData.newPlainText(label, MESSAGE))

            navigator.clearFromClipboard(LABEL)

            assertEquals("label $label", MESSAGE, textToPaste())
        }
    }

    @Test
    fun textCopiedAfterTheMessage_staysOnTheClipboard() {
        navigator.copyToClipboard(LABEL, MESSAGE)
        clipboard.setPrimaryClip(ClipData.newPlainText(null, "Example-Home-5G"))

        navigator.clearFromClipboard(LABEL)

        assertEquals("Example-Home-5G", textToPaste())
    }

    private fun textToPaste(): String? =
        clipboard.primaryClip
            ?.getItemAt(0)
            ?.text
            ?.toString()
}
