package com.kingpaging.qwelcome.navigation

import android.content.ActivityNotFoundException
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val PHONE = "+15025550123"
private const val MESSAGE = "Hi Jordan Example,\nWi-Fi: Example-Home-5G\nPassword: fiber & demo #2026 🚀"

/** What the app hands to Android for each button. No other app is opened. */
@RunWith(AndroidJUnit4::class)
class AndroidNavigatorHandoffTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<Intent>()
    private var hasApp = true

    private val context =
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun startActivity(intent: Intent) {
                opened += intent
                if (!hasApp) throw ActivityNotFoundException()
            }
        }
    private val navigator = AndroidNavigator(context)

    @Test
    fun sms_getsTheNumberAndTheWholeText() {
        assertTrue(composeRule.runOnUiThread { navigator.openSms(PHONE, MESSAGE) })

        val intent = opened.single()
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("smsto", intent.data?.scheme)
        assertEquals(PHONE, intent.data?.schemeSpecificPart)
        assertEquals(MESSAGE, intent.getStringExtra("sms_body"))
    }

    @Test
    fun withoutAMessagingApp_nothingElseIsOpened() {
        hasApp = false

        assertFalse(composeRule.runOnUiThread { navigator.openSms(PHONE, MESSAGE) })

        // One try, and no empty window with a choice of no apps after it.
        assertEquals(Intent.ACTION_SENDTO, opened.single().action)
    }

    @Test
    fun share_carriesTheWholeText() {
        composeRule.runOnUiThread { navigator.shareText(MESSAGE) }

        val chooser = opened.single()
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val inside = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)
        assertEquals(MESSAGE, inside?.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun copiedMessage_isMarkedAsSensitive() {
        // Android lets only the app in front look at the clipboard.
        composeRule.waitUntil(timeoutMillis = 5_000) { composeRule.activity.hasWindowFocus() }
        navigator.copyToClipboard("Hello by QKing test message", MESSAGE)

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val description = clipboard.primaryClipDescription
        assertNotNull(description)
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        assertTrue(description!!.extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
        navigator.clearFromClipboard("Hello by QKing test message")
    }
}
