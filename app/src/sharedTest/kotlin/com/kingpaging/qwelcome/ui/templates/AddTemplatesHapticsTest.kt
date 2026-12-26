package com.kingpaging.qwelcome.ui.templates

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesUiState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The result of reading or adding templates can be felt, once for every try. */
@RunWith(AndroidJUnit4::class)
class AddTemplatesHapticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun everyResult_buzzesOnce_alsoAfterThePhoneWasTurned() {
        val results = Channel<Boolean>(Channel.BUFFERED)
        val shownResults = results.receiveAsFlow()
        val haptic = FakeHapticFeedback()
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(LocalHapticFeedback provides haptic) {
                    AddTemplatesScreen(
                        uiState = AddTemplatesUiState.Unusable.UNREADABLE,
                        isFile = false,
                        onRetry = {},
                        onChooseReplace = { _, _ -> },
                        onConfirm = {},
                        onClose = {},
                        results = shownResults,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptic.buzzes)

        listOf(false, false, true).forEach { results.trySend(it) }
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertEquals(
            listOf(HapticFeedbackType.Reject, HapticFeedbackType.Reject, HapticFeedbackType.Confirm),
            haptic.buzzes,
        )
    }
}
