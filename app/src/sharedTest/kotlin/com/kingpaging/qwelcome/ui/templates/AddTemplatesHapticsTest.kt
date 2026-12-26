package com.kingpaging.qwelcome.ui.templates

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SharedOutcome
import com.kingpaging.qwelcome.data.SharedRead
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The result of adding templates can be felt, and only once. */
@RunWith(AndroidJUnit4::class)
class AddTemplatesHapticsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val template =
        Template(name = "Business install", content = "Dear {{ customer_name }}, {{ ssid }} is ready.")
    private val review =
        AddTemplatesUiState.Review(
            SharedRead.Templates(listOf(template)),
            listOf(SharedOutcome.Added(template, template)),
            "default",
        )
    private val added = AddTemplatesUiState.Added(review.outcomes, template)
    private val haptic = FakeHapticFeedback()
    private var uiState by mutableStateOf<AddTemplatesUiState>(review)

    @Test
    fun addedTemplates_buzzOnceForWorked() {
        show(result = added)
        tapAdd()

        assertEquals(listOf(HapticFeedbackType.Confirm), haptic.buzzes)
    }

    @Test
    fun aFailedSave_buzzesOnceForFailed() {
        show(result = review.copy(saveFailed = true))
        tapAdd()

        assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes)
    }

    @Test
    fun everyFailedTry_buzzesOnce() {
        var attempts = 0
        show { review.copy(saveFailed = true, saveAttempts = ++attempts) }
        tapAdd()
        tapAdd()

        assertEquals(List(2) { HapticFeedbackType.Reject }, haptic.buzzes)
    }

    @Test
    fun turningThePhoneWhileSaving_keepsTheBuzz() {
        val restoration = StateRestorationTester(composeRule)
        show(restoration::setContent) { review.copy(isSaving = true) }
        tapAdd()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.runOnIdle { uiState = added }
        composeRule.waitForIdle()

        assertEquals(listOf(HapticFeedbackType.Confirm), haptic.buzzes)
    }

    @Test
    fun aResultThatIsOnlyShownAgain_doesNotBuzz() {
        uiState = added
        show(result = added)
        composeRule.waitForIdle()

        assertEquals(emptyList<HapticFeedbackType>(), haptic.buzzes)
    }

    private fun show(result: AddTemplatesUiState) = show { result }

    private fun show(
        setContent: (@Composable () -> Unit) -> Unit = composeRule::setContent,
        result: () -> AddTemplatesUiState,
    ) = setContent {
        CyberpunkTheme {
            CompositionLocalProvider(LocalHapticFeedback provides haptic) {
                AddTemplatesScreen(
                    uiState = uiState,
                    isFile = false,
                    onRetry = null,
                    onChooseReplace = { _, _ -> },
                    onConfirm = { uiState = result() },
                    onClose = {},
                )
            }
        }
    }

    private fun tapAdd() {
        val label = composeRule.activity.resources.getQuantityString(R.plurals.add_confirm, 1, 1)
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(label))
        composeRule.onNodeWithText(label).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }
}
