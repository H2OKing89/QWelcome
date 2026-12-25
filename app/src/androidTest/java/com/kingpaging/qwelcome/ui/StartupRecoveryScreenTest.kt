package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StartupRecoveryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun settingsThatCouldNotBeRead_canBeTriedAgain() {
        var retries = 0
        composeRule.setContent {
            CyberpunkTheme {
                StartupRecoveryScreen(state = AppStartupState.Failed, onRetry = { retries++ })
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.startup_retry)).performClick()

        composeRule.runOnIdle { assertEquals(1, retries) }
    }
}
