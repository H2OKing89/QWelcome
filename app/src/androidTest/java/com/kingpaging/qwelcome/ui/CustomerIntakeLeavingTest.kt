package com.kingpaging.qwelcome.ui

import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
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
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What a filled form does when the technician leaves the app. */
@RunWith(AndroidJUnit4::class)
class CustomerIntakeLeavingTest {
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
        composeRule
            .onNode(
                hasSetTextAction() and hasText(appContext.getString(R.string.label_customer_name), substring = true),
            ).performTextInput("Jordan Example")
        composeRule.waitForIdle()
    }

    @Test
    fun undoBar_isGoneAfterLeavingTheApp() {
        val undo = composeRule.onNodeWithText(appContext.getString(R.string.action_undo))
        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.content_desc_new_customer))
            .performSemanticsAction(SemanticsActions.OnClick)
        undo.assertIsDisplayed()

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        // The details behind Undo are dropped on leaving, so a bar that stayed would do nothing.
        undo.assertDoesNotExist()
    }

    @Test
    fun back_onAndroid11AndOlder_keepsTheFilledForm() {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.S)

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

        assertFalse(composeRule.activity.isFinishing)
    }
}
