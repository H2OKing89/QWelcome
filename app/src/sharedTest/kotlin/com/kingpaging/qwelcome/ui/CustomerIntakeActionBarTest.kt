package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.testutil.onlyOnAPhone
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerIntakeActionBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val phone = mutableStateOf("5025550123")
    private val keyboardOpen = mutableStateOf(false)
    private val fontScale = mutableStateOf(1f)
    private val width = mutableStateOf(384.dp)
    private val taps = mutableListOf<String>()

    @Test
    fun textButton_namesTheNumber() {
        setBar()

        button(R.string.action_sms).assert(hasText("(502) 555-0123"))
    }

    @Test
    fun textButton_showsNoHalfTypedOrForeignNumber() {
        setBar()

        listOf("502555", "+47 22 12 34 56").forEach { number ->
            phone.value = number
            composeRule.onNodeWithText(number, substring = true).assertDoesNotExist()
            button(R.string.action_sms).assertIsDisplayed()
        }
    }

    @Test
    fun everyButton_callsItsOwnAction() {
        setBar()

        button(R.string.action_sms).performClick()
        button(R.string.action_show_qr).performClick()
        share().performClick()

        composeRule.runOnIdle { assertEquals(listOf("text", "qr", "share"), taps) }
    }

    @Test
    fun keyboard_changesNothingInTheRow() {
        setBar()
        val before = share().getUnclippedBoundsInRoot()

        keyboardOpen.value = true

        assertEquals(before, share().getUnclippedBoundsInRoot())
    }

    @Test
    fun number_isNeverCutOff() {
        onlyOnAPhone("measures text")
        setBar()

        listOf(320.dp, 344.dp, 360.dp, 384.dp, 411.dp, 448.dp).forEach { windowWidth ->
            listOf(1f, 1.15f, 1.3f, 1.5f, 2f).forEach { scale ->
                width.value = windowWidth
                fontScale.value = scale
                composeRule.onNodeWithTag(BAR).assertWidthIsEqualTo(windowWidth)
                val button = button(R.string.action_sms).getUnclippedBoundsInRoot()
                val node = composeRule.onNodeWithText("(502) 555-0123", useUnmergedTree = true)
                val number = node.getUnclippedBoundsInRoot()
                val case = "$windowWidth $scale $number in $button"
                node.assertIsDisplayed()
                assertTrue(case, number.left >= button.left && number.right <= button.right)
                assertTrue(case, number.top >= button.top && number.bottom <= button.bottom)
                val layouts = mutableListOf<TextLayoutResult>()
                node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                val text = layouts.single()
                assertEquals(case, 1, text.lineCount)
                val needed = text.getLineRight(0) - text.getLineLeft(0)
                assertTrue("$case needs $needed, has ${text.size}", needed <= text.size.width + 1)
                assertTrue(
                    "$case needs ${text.getLineBottom(0)}, has ${text.size}",
                    text.getLineBottom(0) <= text.size.height + 1,
                )
            }
        }
    }

    @Test
    fun veryLargeText_stacksTheButtonsAndKeepsOnlyTextWhileTyping() {
        fontScale.value = 2f
        setBar()
        val text = button(R.string.action_sms).getUnclippedBoundsInRoot()
        assertTrue(button(R.string.action_show_qr).getUnclippedBoundsInRoot().top >= text.bottom)

        keyboardOpen.value = true
        button(R.string.action_sms).assertIsDisplayed()
        button(R.string.action_show_qr).assertDoesNotExist()
    }

    @Test
    fun bothButtons_keepPlaceAndSizeWhateverTheNumber() {
        onlyOnAPhone("measures text")
        setBar()
        keyboardOpen.value = true

        listOf(320.dp, 360.dp, 384.dp).forEach { windowWidth ->
            listOf(1f, 1.15f, 1.3f).forEach { scale ->
                width.value = windowWidth
                fontScale.value = scale
                composeRule.onNodeWithTag(BAR).assertWidthIsEqualTo(windowWidth)
                val bounds =
                    listOf("", "5025550123").map { number ->
                        phone.value = number
                        val text = button(R.string.action_sms).getUnclippedBoundsInRoot()
                        val qr = button(R.string.action_show_qr).getUnclippedBoundsInRoot()
                        assertEquals("$windowWidth $scale", text.top, qr.top)
                        assertEquals("$windowWidth $scale", text.bottom, qr.bottom)
                        assertTrue("$windowWidth $scale ${text.bottom}", text.bottom <= MAX_HEIGHT_WHILE_TYPING)
                        text to qr
                    }
                assertEquals("$windowWidth $scale", bounds[0], bounds[1])
            }
        }
    }

    private fun button(
        @StringRes label: Int,
    ) = composeRule.onNodeWithText(context.getString(label))

    private fun share() = composeRule.onNodeWithContentDescription(context.getString(R.string.action_share))

    private fun setBar() =
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale.value),
            ) {
                CyberpunkTheme {
                    // Also wider than the phone that runs the test.
                    Box(Modifier.requiredWidth(width.value).testTag(BAR)) {
                        CustomerIntakeActionBar(
                            customerPhone = phone.value,
                            onSmsClick = { taps += "text" },
                            onShowQrClick = { taps += "qr" },
                            onShareClick = { taps += "share" },
                            keyboardOpen = keyboardOpen.value,
                        )
                    }
                }
            }
        }

    private companion object {
        const val BAR = "bar"
        val MAX_HEIGHT_WHILE_TYPING = 95.dp
    }
}
