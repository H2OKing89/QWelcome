package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

        listOf(R.string.action_sms, R.string.action_show_qr, R.string.action_share, R.string.action_copy)
            .forEach { button(it).performClick() }

        composeRule.runOnIdle { assertEquals(listOf("text", "qr", "share", "copy"), taps) }
    }

    @Test
    fun whileTyping_shareAndCopyStepAside() {
        keyboardOpen.value = true
        setBar()

        button(R.string.action_sms).assertIsDisplayed()
        button(R.string.action_show_qr).assertIsDisplayed()
        button(R.string.action_share).assertDoesNotExist()
        button(R.string.action_copy).assertDoesNotExist()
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

    private fun setBar() =
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale.value),
            ) {
                CyberpunkTheme {
                    Box(Modifier.width(width.value)) {
                        CustomerIntakeActionBar(
                            customerPhone = phone.value,
                            copySuccess = false,
                            onSmsClick = { taps += "text" },
                            onShowQrClick = { taps += "qr" },
                            onShareClick = { taps += "share" },
                            onCopyClick = { taps += "copy" },
                            keyboardOpen = keyboardOpen.value,
                        )
                    }
                }
            }
        }

    private companion object {
        val MAX_HEIGHT_WHILE_TYPING = 95.dp
    }
}
