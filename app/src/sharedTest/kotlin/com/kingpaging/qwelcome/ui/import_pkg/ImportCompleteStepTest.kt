package com.kingpaging.qwelcome.ui.import_pkg

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class ImportCompleteStepTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun doneAction_invokesCallback() {
        val doneInvoked = AtomicBoolean(false)

        composeRule.setContent {
            CyberpunkTheme {
                ImportCompleteStep(profileImported = false, onDone = { doneInvoked.set(true) })
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(R.string.action_done)).performClick()

        assertTrue(doneInvoked.get())
    }

    @Test
    fun finishPage_speaksOfRestoredDataOnlyAfterAFullBackup() {
        var profileImported by mutableStateOf(false)
        composeRule.setContent {
            CyberpunkTheme {
                ImportCompleteStep(profileImported = profileImported, onDone = {})
            }
        }

        composeRule.onNodeWithText("Your templates are ready to use.").assertIsDisplayed()
        composeRule.onNodeWithText("restored", substring = true).assertDoesNotExist()

        composeRule.runOnIdle { profileImported = true }

        composeRule.onNodeWithText("Your data has been successfully restored.").assertIsDisplayed()
    }

    @Test
    fun popUpAfterAnImport_isOneCorrectSentence() {
        val resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources

        fun popUp(
            templates: Int,
            profile: Boolean,
        ) = importSuccessMessage(resources, ImportEvent.ImportSuccess(templates, profile))

        assertEquals("1 template and your profile were imported", popUp(templates = 1, profile = true))
        assertEquals("3 templates and your profile were imported", popUp(templates = 3, profile = true))
        assertEquals("Successfully imported 3 templates", popUp(templates = 3, profile = false))
    }
}
