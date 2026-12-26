package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartupRecoveryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var retries = 0
    private var startsWithDefaults = 0

    @Test
    fun damagedSettings_areReplacedOnlyAfterConfirmation() {
        showFailure(settingsDamaged = true)
        composeRule.onNodeWithText(text(R.string.startup_damaged_body)).assertIsDisplayed()

        tap(R.string.startup_use_defaults)
        composeRule.onNodeWithText(text(R.string.startup_confirm_body)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.startup_cancel)).performClick()
        composeRule.onNodeWithText(text(R.string.startup_confirm_title)).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(0, startsWithDefaults) }

        tap(R.string.startup_use_defaults)
        composeRule.onNodeWithText(text(R.string.startup_confirm_continue)).performClick()
        composeRule.onNodeWithText(text(R.string.startup_confirm_title)).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(1, startsWithDefaults) }
    }

    @Test
    fun settingsThatCouldNotBeRead_canOnlyBeTriedAgain() {
        showFailure(settingsDamaged = false)
        composeRule.onNodeWithText(text(R.string.startup_failed_body)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.startup_use_defaults)).assertDoesNotExist()

        tap(R.string.startup_retry)

        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    private fun showFailure(settingsDamaged: Boolean) {
        composeRule.setContent {
            CyberpunkTheme {
                StartupRecoveryScreen(
                    state = AppStartupState.Failed(settingsDamaged),
                    onRetry = { retries++ },
                    onStartWithDefaults = { startsWithDefaults++ },
                )
            }
        }
    }

    private fun tap(label: Int) {
        composeRule.onNodeWithText(text(label)).performScrollTo().performClick()
    }

    private fun text(id: Int) = context.getString(id)
}
