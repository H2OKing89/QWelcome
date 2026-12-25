package com.kingpaging.qwelcome.ui.components

import android.content.Context
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MINUTE_MILLIS = 60_000L

/** The sheet in its own window, as a customer stands in front of it. */
@RunWith(AndroidJUnit4::class)
class QrCodeBottomSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun openSheet() {
        composeRule.setContent {
            CyberpunkTheme {
                QrCodeBottomSheet(ssid = "Example-Home-5G", password = "fiber-demo-2026", onDismiss = {})
            }
        }
    }

    @Test
    fun screenStaysOnForFiveMinutesAndNoLonger() {
        assertTrue(keepsScreenOn())

        composeRule.mainClock.advanceTimeBy(4 * MINUTE_MILLIS)
        assertTrue(keepsScreenOn())

        composeRule.mainClock.advanceTimeBy(MINUTE_MILLIS)
        assertFalse(keepsScreenOn())
    }

    @Test
    fun handleHasANameAndRoomForAFinger() {
        composeRule
            .onNodeWithContentDescription("Drag handle")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
    }

    /** What the sheet's window asks Android for. */
    private fun keepsScreenOn(): Boolean {
        val sheet = composeRule.onNodeWithText(context.getString(R.string.action_save)).fetchSemanticsNode().root
        return (sheet as ViewRootForTest).view.keepScreenOn
    }
}
