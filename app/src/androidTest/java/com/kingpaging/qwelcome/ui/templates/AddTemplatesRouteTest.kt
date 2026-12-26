package com.kingpaging.qwelcome.ui.templates

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.QWelcomeApplication
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateText
import com.kingpaging.qwelcome.di.LocalSoundPlayer
import com.kingpaging.qwelcome.testutil.FakeSoundPlayer
import com.kingpaging.qwelcome.testutil.resetTemplates
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesUiState
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddTemplatesRouteTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val application: QWelcomeApplication = ApplicationProvider.getApplicationContext()
    private val store: SettingsStore = application.appContainer.settingsStore
    private val restoration by lazy { StateRestorationTester(composeRule) }
    private val mine =
        Template(
            id = "aaaaaaaa-0000-4000-8000-00000000000a",
            name = "Repair visit",
            content = "Hi {{ customer_name }}, {{ ssid }} works again.",
        )
    private var closed = 0
    private var viewModel = newViewModel()

    @Before
    fun startWithOneTemplateInUse() =
        runBlocking {
            application.resetTemplates()
            store.saveTemplate(mine)
            store.setActiveTemplate(mine.id)
            Unit
        }

    @After
    fun clear() =
        runBlocking {
            application.resetTemplates()
            copy(ClipData.newPlainText("", ""))
        }

    /** Android 8 hands out the clipboard only on the main thread. */
    private fun copy(clip: ClipData) =
        composeRule.runOnUiThread {
            (application.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
        }

    private fun newViewModel() = AddTemplatesViewModel(application.appContainer.importExportRepository)

    private fun paste(clip: ClipData) {
        copy(clip)
        restoration.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(LocalSoundPlayer provides FakeSoundPlayer()) {
                    AddTemplatesRoute(viewModel, fromClipboard = true, onClose = { closed++ })
                }
            }
        }
        composeRule.waitUntil(TIMEOUT) { viewModel.uiState.value != AddTemplatesUiState.Reading }
        composeRule.waitForIdle()
    }

    private fun paste(template: Template) = paste(ClipData.newPlainText("chat", TemplateText.write(template)))

    private fun scrollTo(text: String): SemanticsNodeInteraction {
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(text))
        return composeRule.onNodeWithText(text)
    }

    private fun tapAndWaitForResult(button: String) {
        scrollTo(button).performClick()
        composeRule.waitUntil(TIMEOUT) { viewModel.uiState.value is AddTemplatesUiState.Added }
    }

    @Test
    fun aNewTemplateIsShownInFullAndAddedAfterTheTap() {
        val shared = Template(name = "Business install", content = "Dear {{ customer_name }}, {{ ssid }} is ready.")
        paste(shared)

        composeRule.onNodeWithText(shared.content).assertIsDisplayed()
        assertEquals(listOf(mine), runBlocking { store.getUserTemplates() })
        tapAndWaitForResult("Add template")

        assertEquals(listOf(mine.name, shared.name), runBlocking { store.getUserTemplates() }.map { it.name })
        assertEquals(mine, runBlocking { store.getActiveTemplate() })
        composeRule.onNodeWithText("Done").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun choosingReplaceOpensMineAndKeepsTheRowInPlace() {
        val newer = mine.copy(content = "Hi {{ customer_name }}. {{ ssid }} is back.\n".repeat(12).trim())
        paste(newer)
        val replace = scrollTo("Replace “${mine.name}”")
        val top = replace.fetchSemanticsNode().boundsInRoot.top

        replace.performClick()
        composeRule.waitForIdle()

        replace.assertIsSelected()
        assertEquals(top, replace.fetchSemanticsNode().boundsInRoot.top, 1f)
        scrollTo(mine.content).assertIsDisplayed()
        tapAndWaitForResult("Replace template")
        val stored = runBlocking { store.getUserTemplates() }.single()
        assertEquals(mine.copy(content = newer.content, modifiedAt = stored.modifiedAt), stored)
    }

    @Test
    fun aCustomerMessageIsNeverShown() {
        paste(ClipData.newPlainText("chat", "Hi Jordan Example, your password is fiber-demo-2026"))

        composeRule.onNodeWithText("No template found in what you copied").assertIsDisplayed()
        composeRule.onNodeWithText("Jordan", substring = true).assertDoesNotExist()
        assertEquals(AddTemplatesUiState.Unusable.NOT_FOUND, viewModel.uiState.value)
    }

    @Test
    fun aCopiedFileIsNotOpened() {
        paste(ClipData.newRawUri("file", Uri.parse("content://example.invalid/template.json")))

        assertEquals(AddTemplatesUiState.Unusable.NOT_FOUND, viewModel.uiState.value)
    }

    /** Android closed the app in between: the page leaves instead of reading the clipboard without a tap. */
    @Test
    fun theClipboardIsNotReadASecondTime() {
        paste(mine.copy(content = mine.content + " Bye"))
        assertEquals(0, closed)
        viewModel = newViewModel()

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertFalse(viewModel.hasStarted)
        assertTrue(closed > 0)
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
