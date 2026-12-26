package com.kingpaging.qwelcome

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kingpaging.qwelcome.testutil.ImportFixtureProvider
import com.kingpaging.qwelcome.testutil.resetTemplates
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenTemplateFileActivityTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val application: QWelcomeApplication = ApplicationProvider.getApplicationContext()
    private val store = application.appContainer.settingsStore
    private val testContext: Context = InstrumentationRegistry.getInstrumentation().context
    private val fixture = ImportFixtureProvider.contentUri(testContext)

    @Before
    @After
    fun emptyLibrary() = runBlocking { application.resetTemplates() }

    private fun open(uri: Uri): ActivityScenario<OpenTemplateFileActivity> =
        ActivityScenario.launch(
            Intent(application, OpenTemplateFileActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/json")
                // Another app must not be able to choose anything beforehand.
                .putExtra("replace", true),
        )

    private fun waitFor(text: String) =
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun storedNames() = runBlocking { store.getUserTemplates() }.map { it.name }

    @Test
    fun aTappedFileIsShownAndStoredOnlyAfterTheTap() {
        open(fixture).use { scenario ->
            waitFor("Fixture Template")
            assertEquals(emptyList<String>(), storedNames())

            scenario.recreate()
            composeRule.onNodeWithText("Add template").performClick()
            waitFor("Done")

            assertEquals(listOf("Fixture Template"), storedNames())
            composeRule.onNodeWithText("Done").performClick()
            composeRule.waitUntil(5_000) { scenario.state == Lifecycle.State.DESTROYED }
        }
    }

    @Test
    fun aFileThatCannotBeReadGivesAPageAndNoCrash() {
        val unreadable =
            listOf(
                Uri.parse("$fixture-missing"),
                Uri.parse("content://nobody.example.invalid/template.json"),
                Uri.parse("file:///data/data/${application.packageName}/files/datastore/user_preferences.pb"),
            )
        unreadable.forEach { uri ->
            open(uri).use {
                waitFor("Hello could not read this")
                composeRule.onNodeWithText("Close").assertExists()
            }
        }
        assertEquals(emptyList<String>(), storedNames())
    }

    @Test
    fun androidOffersHelloForATemplateFileOnce() {
        val intent =
            Intent(
                Intent.ACTION_VIEW,
            ).setDataAndType(fixture, "application/json").setPackage(application.packageName)
        val found = application.packageManager.queryIntentActivities(intent, 0).map { it.activityInfo.name }
        assertTrue(found.toString(), found == listOf(OpenTemplateFileActivity::class.java.name))
    }
}
