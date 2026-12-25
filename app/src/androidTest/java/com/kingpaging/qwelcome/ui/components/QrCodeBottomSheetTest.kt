package com.kingpaging.qwelcome.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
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

    /** Request codes of the storage permission questions, which stay open until the test answers. */
    private val questions = mutableListOf<Int>()
    private val permissions =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                questions += requestCode
            }
        }

    @Before
    fun openSheet() {
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = permissions
            }
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                CyberpunkTheme {
                    QrCodeBottomSheet(ssid = "Example-Home-5G", password = "fiber-demo-2026", onDismiss = {})
                }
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

    /** Android answers a second question with no at once, so the first one would seem to be refused. */
    @Test
    fun onAndroid9AndOlder_aSecondTapOnSaveWaitsForTheAnswer() {
        assumeTrue(Build.VERSION.SDK_INT <= Build.VERSION_CODES.P && !mayWriteStorage())
        val save = composeRule.onNodeWithText(context.getString(R.string.action_save))

        repeat(2) { save.performClick() }
        composeRule.runOnIdle { assertEquals(1, questions.size) }

        composeRule.runOnIdle { permissions.dispatchResult(questions.single(), false) }
        save.performClick()
        composeRule.runOnIdle { assertEquals("Save can ask again after a no", 2, questions.size) }
    }

    private fun mayWriteStorage(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

    /** What the sheet's window asks Android for. */
    private fun keepsScreenOn(): Boolean {
        val sheet = composeRule.onNodeWithText(context.getString(R.string.action_save)).fetchSemanticsNode().root
        return (sheet as ViewRootForTest).view.keepScreenOn
    }
}
