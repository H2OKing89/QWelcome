package com.kingpaging.qwelcome.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalSoundPlayer
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.navigation.AndroidNavigator
import com.kingpaging.qwelcome.testutil.FakeSoundPlayer
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * One visit from the empty form to the next customer, with the built-in message and the code that really
 * hands the text to Android. On the oldest Android the app supports, and on the one most phones have.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.O, Build.VERSION_CODES.VANILLA_ICE_CREAM])
class WholeVisitTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val fields =
        mapOf(
            R.string.label_customer_name to "JORDAN EXAMPLE",
            R.string.label_customer_phone to "5025550123",
            R.string.label_account_number to "100200300",
            R.string.label_wifi_ssid to "Example-Home-5G",
            R.string.label_wifi_password to "fiber-demo-2026",
        )

    @Before
    fun setUp() {
        val settingsStore = SettingsStore(app)
        val resources = AndroidResourceProvider(app)
        val intake = CustomerIntakeViewModel(SavedStateHandle(), settingsStore, resources)
        val templates = TemplateSelectionViewModel(settingsStore, resources)
        composeRule.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalCustomerIntakeViewModel provides intake,
                    LocalTemplateSelectionViewModel provides templates,
                    LocalNavigator provides AndroidNavigator(app),
                    LocalSoundPlayer provides FakeSoundPlayer(),
                ) {
                    CustomerIntakeRoute(onOpenSettings = {})
                }
            }
        }
        fields.forEach { (label, value) -> field(label).performTextInput(value) }
    }

    @Test
    fun theMessageReachesMessagesWithNumberAndEveryDetail() {
        tap(R.string.action_sms)

        val intent = nextStartedActivity()
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("smsto:+15025550123", Uri.decode(intent.dataString))
        assertIsWholeMessage(intent.getStringExtra("sms_body").orEmpty())
    }

    @Test
    fun aCopiedMessageIsGoneWithTheNextCustomer() {
        tap(R.string.action_copy)
        composeRule.waitUntil(timeoutMillis = 5_000) { copiedText() != null }
        assertIsWholeMessage(copiedText().orEmpty())

        composeRule
            .onNodeWithContentDescription(app.getString(R.string.content_desc_new_customer))
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        assertTrue(copiedText().isNullOrEmpty())
        fields.keys.forEach { label ->
            field(label).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        }
    }

    private fun assertIsWholeMessage(message: String) {
        listOf("Jordan Example", "Example-Home-5G", "fiber-demo-2026", "100200300").forEach { detail ->
            assertTrue(detail, detail in message)
        }
        assertFalse("{{" in message)
    }

    private fun nextStartedActivity(): Intent {
        var intent: Intent? = null
        composeRule.waitUntil(timeoutMillis = 5_000) {
            intent = shadowOf(app).nextStartedActivity
            intent != null
        }
        return checkNotNull(intent)
    }

    private fun copiedText(): String? {
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        return clipboard.primaryClip
            ?.getItemAt(0)
            ?.text
            ?.toString()
    }

    private fun tap(
        @StringRes label: Int,
    ) = composeRule.onNodeWithText(app.getString(label)).performSemanticsAction(SemanticsActions.OnClick)

    private fun field(
        @StringRes label: Int,
    ) = composeRule.onNode(hasSetTextAction() and hasText(app.getString(label), substring = true))
}
