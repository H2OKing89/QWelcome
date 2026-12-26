package com.kingpaging.qwelcome.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalSoundPlayer
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeSoundPlayer
import com.kingpaging.qwelcome.testutil.onlyOnAPhone
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Speaks to the fields the way a keyboard does. The calls were recorded from the Samsung keyboard:
 * its clipboard list commits the whole text at once, a swiped word is composed.
 */
@RunWith(AndroidJUnit4::class)
class CustomerIntakePasteTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val appContext: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        val settingsStore = SettingsStore(appContext)
        val resourceProvider = AndroidResourceProvider(appContext)
        val intakeViewModel = CustomerIntakeViewModel(SavedStateHandle(), settingsStore, resourceProvider)
        val templateViewModel = TemplateSelectionViewModel(settingsStore, resourceProvider)
        composeRule.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalCustomerIntakeViewModel provides intakeViewModel,
                    LocalTemplateSelectionViewModel provides templateViewModel,
                    LocalNavigator provides FakeNavigator(),
                    LocalSoundPlayer provides FakeSoundPlayer(),
                ) {
                    CustomerIntakeRoute(onOpenSettings = {})
                }
            }
        }
    }

    @Test
    fun fiveItemsInARow_landInTheirFields() {
        field(R.string.label_customer_name).performScrollTo().performClick()
        val details =
            listOf(
                R.string.label_customer_name to "Jordan Example",
                R.string.label_customer_phone to "(502) 555-0123",
                R.string.label_account_number to "100200300",
                R.string.label_wifi_ssid to "Example",
                R.string.label_wifi_password to "fiber-demo-2026",
            )
        details.forEach { (label, value) ->
            field(label).assertIsFocused()
            keyboard { commitText(value, 1) }
        }

        details.forEach { (label, value) -> assertText(label, value) }
        field(R.string.label_customer_phone).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
        field(R.string.label_wifi_password).assertIsFocused()
    }

    @Test
    fun startingAtTheAccountNumber_goesOnAtTheTop() {
        field(R.string.label_account_number).performScrollTo().performClick()
        listOf("100200300", "Example-Home-5G", "fiber-demo-2026", "Jordan Example\n").forEach { value ->
            keyboard { commitText(value, 1) }
        }

        field(R.string.label_customer_phone).assertIsFocused()
        assertText(R.string.label_customer_name, "Jordan Example ")
    }

    @Test
    fun swipedAndTypedWords_keepTheCursor() {
        listOf(R.string.label_customer_name, R.string.label_wifi_ssid).forEach { label ->
            field(label).performScrollTo().performClick()
            keyboard { setComposingText("Jordan", 1) }
            keyboard { finishComposingText() }
            keyboard { commitText(" ", 1) }
            keyboard { setComposingText("Example", 1) }
            keyboard { finishComposingText() }

            field(label).assertIsFocused()
            assertText(label, "Jordan Example")
        }

        field(R.string.label_wifi_password).performScrollTo().performClick()
        "fiber-demo-2026".forEach { letter -> keyboard { commitText(letter.toString(), 1) } }
        field(R.string.label_wifi_password).assertIsFocused()
        assertText(R.string.label_wifi_password, "fiber-demo-2026")
    }

    @Test
    fun oneEmoji_keepsTheCursor() {
        // A face, a hand with its colour, and the key 1. They are two, four and three characters long.
        listOf("\uD83D\uDE00", "\uD83D\uDC4D\uD83C\uDFFD", "1\uFE0F\u20E3").forEach { emoji ->
            field(R.string.label_wifi_ssid).performScrollTo().performClick()
            keyboard { commitText(emoji, 1) }
            assertText(R.string.label_wifi_ssid, emoji)
            field(R.string.label_wifi_ssid).assertIsFocused()
            keyboard { deleteSurroundingText(emoji.length, 0) }
        }
    }

    @Test
    fun aNameOfSymbols_countsAsPasted() {
        field(R.string.label_wifi_ssid).performScrollTo().performClick()
        keyboard { commitText("---", 1) }
        field(R.string.label_wifi_password).assertIsFocused()
    }

    @Test
    fun aLoneLineBreak_doesNotHideTheNextPaste() {
        field(R.string.label_wifi_ssid).performScrollTo().performClick()
        keyboard { commitText("\n", 1) }
        field(R.string.label_wifi_ssid).assertIsFocused()
        keyboard { commitText("Example-Home-5G", 1) }
        field(R.string.label_wifi_password).assertIsFocused()
        assertText(R.string.label_wifi_ssid, "Example-Home-5G")
    }

    @Test
    fun errorsAndCorrections_keepTheCursor() {
        field(R.string.label_customer_phone).performScrollTo().performClick()
        keyboard { commitText("555-0123", 1) }
        field(R.string.label_customer_phone).assertIsFocused()

        // The rest is added to a field that is no longer empty.
        keyboard {
            setSelection(0, 0)
            commitText("502-", 1)
        }
        field(R.string.label_customer_phone).assertIsFocused()
        assertText(R.string.label_customer_phone, "502-555-0123")
    }

    @Test
    fun typing_isCalmUntilTheFieldIsLeft() {
        val phone = field(R.string.label_customer_phone)
        val noError = SemanticsMatcher.keyNotDefined(SemanticsProperties.Error)
        phone.performScrollTo().performClick()
        val height = phone.fetchSemanticsNode().size.height
        "502555".forEach { digit ->
            keyboard { commitText(digit.toString(), 1) }
            phone.assert(noError)
            assertEquals(height, phone.fetchSemanticsNode().size.height)
        }

        field(R.string.label_customer_name).performScrollTo().performClick()
        val partial = appContext.getString(R.string.error_phone_partial, 6)
        phone.assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, partial))

        phone.performScrollTo().performClick()
        keyboard {
            setSelection(6, 6)
            commitText("0", 1)
        }
        phone.assert(noError)
        "123".forEach { digit -> keyboard { commitText(digit.toString(), 1) } }
        field(R.string.label_customer_name).performScrollTo().performClick()
        phone.assert(noError)
        assertText(R.string.label_customer_phone, "(502) 555-0123")

        // Still ordinary text: the last digit can be replaced.
        phone.performScrollTo().performClick()
        keyboard {
            setSelection(14, 14)
            deleteSurroundingText(1, 0)
            commitText("4", 1)
        }
        assertText(R.string.label_customer_phone, "(502) 555-0124")
    }

    @Test
    fun withAScreenReader_nothingMovesByItself() {
        onlyOnAPhone("needs Android's accessibility service")
        val accessibility = appContext.getSystemService(AccessibilityManager::class.java)
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val service = automation.serviceInfo
        val flagsBefore = service.flags
        try {
            automation.serviceInfo =
                service.apply { flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE }
            composeRule.waitUntil(timeoutMillis = 5_000) { accessibility.isTouchExplorationEnabled }

            field(R.string.label_customer_name).performScrollTo().performClick()
            keyboard { commitText("Jordan Example", 1) }

            field(R.string.label_customer_name).assertIsFocused()
            assertText(R.string.label_customer_name, "Jordan Example")
        } finally {
            automation.serviceInfo = service.apply { flags = flagsBefore }
            composeRule.waitUntil(timeoutMillis = 5_000) { !accessibility.isTouchExplorationEnabled }
        }
    }

    /** One step of the keyboard, sent to the field that has the cursor at that moment. */
    private fun keyboard(step: InputConnection.() -> Unit) {
        composeRule.runOnIdle {
            val window = composeRule.activity.window
            val view = checkNotNull(window.decorView.findFocus())
            checkNotNull(view.onCreateInputConnection(EditorInfo())).step()
        }
        composeRule.waitForIdle()
    }

    private fun assertText(
        @StringRes label: Int,
        text: String,
    ) {
        field(label).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text)))
    }

    private fun field(
        @StringRes label: Int,
    ) = composeRule.onNode(hasSetTextAction() and hasText(appContext.getString(label), substring = true))
}
