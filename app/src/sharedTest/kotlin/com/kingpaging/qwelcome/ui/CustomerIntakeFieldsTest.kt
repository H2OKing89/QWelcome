package com.kingpaging.qwelcome.ui

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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

private const val EASILY_CONFUSED = "Il1 fi"

/** What the fields of the form tell the password manager, the keyboard and the eye. */
@RunWith(AndroidJUnit4::class)
class CustomerIntakeFieldsTest {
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

    /** To Android the two menus are text fields too, and one of them is enough to start the password manager. */
    @Test
    fun noField_isShownToThePasswordManager() {
        val isTextField = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
        val templateMenu = isTextField and hasText(appContext.getString(R.string.label_template))
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(templateMenu).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule
            .onNodeWithText(appContext.getString(R.string.label_advanced_wifi_options))
            .performScrollTo()
            .performClick()
        composeRule.onNode(isTextField and hasText(appContext.getString(R.string.label_wifi_security))).assertExists()

        composeRule
            .onAllNodes(isTextField)
            .assertAll(SemanticsMatcher.expectValue(SemanticsProperties.ContentDataType, ContentDataType.None))
    }

    @Test
    fun wifiDetails_giveEveryCharacterTheSameWidth() {
        onlyOnAPhone("needs real fonts")
        listOf(R.string.label_wifi_ssid, R.string.label_wifi_password).forEach { label ->
            field(label).performScrollTo().performTextInput(EASILY_CONFUSED)

            val layouts = mutableListOf<TextLayoutResult>()
            field(label).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

            // In the normal font "fi" is one sign, and I and l are the same stroke.
            val widths = EASILY_CONFUSED.indices.map { layouts.single().getBoundingBox(it).width }
            widths.forEach { assertEquals("$widths", widths.first(), it, 0.1f) }
        }
    }

    @Test
    fun keyboard_leavesNamesAloneAndDoesNotLearnThePassword() {
        val name = inputTypeOf(R.string.label_customer_name)
        assertEquals("correction", 0, name and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        assertEquals(
            "capital for each word",
            InputType.TYPE_TEXT_FLAG_CAP_WORDS,
            name and InputType.TYPE_TEXT_FLAG_CAP_WORDS,
        )

        val password = inputTypeOf(R.string.label_wifi_password)
        assertEquals(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            password and (InputType.TYPE_MASK_CLASS or InputType.TYPE_MASK_VARIATION),
        )
    }

    /** The keyboard's clipboard list hands over copied text as it is, with the end of its line. */
    @Test
    fun copiedLines_areShownAsTheyGoOut() {
        mapOf(
            R.string.label_customer_name to ("Jordan\r\nExample\r\n" to "Jordan Example "),
            R.string.label_wifi_ssid to ("\tExample-Home-5G\r\n" to "Example-Home-5G"),
            R.string.label_wifi_password to ("\nfiber-demo-2026\n" to "fiber-demo-2026"),
        ).forEach { (label, texts) ->
            val (copied, shown) = texts
            field(label).performScrollTo().performTextInput(copied)

            field(label)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(shown)))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(shown.length)))
        }
    }

    @Test
    fun hiddenCharactersInWifiDetails_arePointedOut() {
        val hint = appContext.getString(R.string.intake_hidden_character_hint)
        listOf(R.string.label_wifi_ssid, R.string.label_wifi_password).forEachIndexed { index, label ->
            // The no-break space stands at the end, where the hint about outer spaces must not take its place.
            field(label).performScrollTo().performTextInput("Example\u200BHome\u00A0")

            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule
                    .onAllNodesWithText(hint, useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .size == index + 1
            }
        }
    }

    /** What Android tells the keyboard about this field. */
    private fun inputTypeOf(
        @StringRes label: Int,
    ): Int {
        field(label).performScrollTo().performClick()
        return composeRule.runOnIdle {
            val editorInfo = EditorInfo()
            composeRule.activity.window.decorView
                .findFocus()
                .onCreateInputConnection(editorInfo)
            editorInfo.inputType
        }
    }

    private fun field(
        @StringRes label: Int,
    ) = composeRule.onNode(hasSetTextAction() and hasText(appContext.getString(label), substring = true))
}
