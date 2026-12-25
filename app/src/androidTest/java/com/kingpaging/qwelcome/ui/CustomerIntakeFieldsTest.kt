package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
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

/** What the fields of the form tell the password manager and the eye. */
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
        listOf(R.string.label_wifi_ssid, R.string.label_wifi_password).forEach { label ->
            field(label).performScrollTo().performTextInput(EASILY_CONFUSED)

            val layouts = mutableListOf<TextLayoutResult>()
            field(label).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

            // In the normal font "fi" is one sign, and I and l are the same stroke.
            val widths = EASILY_CONFUSED.indices.map { layouts.single().getBoundingBox(it).width }
            widths.forEach { assertEquals("$widths", widths.first(), it, 0.1f) }
        }
    }

    private fun field(
        @StringRes label: Int,
    ) = composeRule.onNode(hasSetTextAction() and hasText(appContext.getString(label), substring = true))
}
