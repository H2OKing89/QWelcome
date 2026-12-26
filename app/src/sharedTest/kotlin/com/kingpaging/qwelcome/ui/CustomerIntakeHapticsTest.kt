package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A tap on the form buzzes once when something is missing or failed, and otherwise not at all. */
@RunWith(AndroidJUnit4::class)
class CustomerIntakeHapticsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val appContext: Context = ApplicationProvider.getApplicationContext()
    private val haptic = FakeHapticFeedback()
    private val navigator = FakeNavigator()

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
                    LocalNavigator provides navigator,
                    LocalHapticFeedback provides haptic,
                ) {
                    CustomerIntakeRoute(onOpenSettings = {})
                }
            }
        }
    }

    @Test
    fun textWithAMissingField_buzzesOnceAndGoesToTheFirstGap() {
        tap(R.string.action_sms)

        composeRule.waitUntil(TIMEOUT) { haptic.buzzes.isNotEmpty() }
        composeRule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes)
        composeRule.onNodeWithText(appContext.getString(R.string.error_name_empty)).assertIsDisplayed()
        field(R.string.label_customer_name).assertIsFocused()
        assertEquals(0, navigator.smsCalls.size)
    }

    @Test
    fun qrCodeWithoutANetwork_buzzesOnce() {
        tap(R.string.action_show_qr)

        composeRule.waitUntil(TIMEOUT) { haptic.buzzes.isNotEmpty() }
        composeRule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes)
    }

    @Test
    fun textWithoutAMessagingApp_buzzesOnce() {
        navigator.hasMessagingApp = false
        fillForm()

        tap(R.string.action_sms)

        composeRule.waitUntil(TIMEOUT) { haptic.buzzes.isNotEmpty() }
        composeRule.waitForIdle()
        assertEquals(1, navigator.smsCalls.size)
        assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes)
    }

    @Test
    fun textThatOpensMessages_doesNotBuzz() {
        fillForm()

        tap(R.string.action_sms)

        composeRule.waitUntil(TIMEOUT) { navigator.smsCalls.isNotEmpty() }
        composeRule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptic.buzzes)
    }

    private fun fillForm() {
        field(R.string.label_customer_name).performTextInput("Jordan Example")
        field(R.string.label_customer_phone).performTextInput("5025550123")
        field(R.string.label_wifi_ssid).performTextInput("Example-Home-5G")
        field(R.string.label_wifi_password).performTextInput("fiber-demo-2026")
        field(R.string.label_account_number).performTextInput("100200300")
    }

    private fun tap(
        @StringRes label: Int,
    ) = composeRule.onNodeWithText(appContext.getString(label)).performSemanticsAction(SemanticsActions.OnClick)

    private fun field(
        @StringRes label: Int,
    ) = composeRule.onNode(hasSetTextAction() and hasText(appContext.getString(label), substring = true))

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
