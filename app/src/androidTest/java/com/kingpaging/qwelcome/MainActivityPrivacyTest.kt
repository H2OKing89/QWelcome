package com.kingpaging.qwelcome

import android.os.Build
import android.view.WindowManager
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.protoDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT_MILLIS = 10_000L

/** What the whole app leaves behind of a customer, with the real window and settings. */
@RunWith(AndroidJUnit4::class)
class MainActivityPrivacyTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val application: QWelcomeApplication = ApplicationProvider.getApplicationContext()
    private lateinit var originalPreferences: UserPreferences

    @Before
    fun setUp() {
        runBlocking {
            originalPreferences = application.protoDataStore.data.first()
            application.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
        }
        // Pictures are blocked until the app knows its settings.
        composeRule.waitUntil(TIMEOUT_MILLIS) { !blocksPictures() }
    }

    @After
    fun tearDown() {
        runBlocking { application.protoDataStore.updateData { originalPreferences } }
    }

    @Test
    fun screenCaptureProtection_reachesTheWindow() {
        setProtection(true)
        composeRule.waitUntil(TIMEOUT_MILLIS) { blocksPictures() }

        setProtection(false)
        composeRule.waitUntil(TIMEOUT_MILLIS) { !blocksPictures() }
    }

    /** Newer versions keep only the card in Recents blank, and screenshots stay possible. */
    @Test
    fun filledForm_isKeptOutOfRecentsBeforeAndroid13() {
        type(R.string.label_customer_name, "Jordan Example")
        composeRule.waitForIdle()
        assertEquals(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU, blocksPictures())

        tapNewCustomer()
        composeRule.waitForIdle()
        assertEquals(false, blocksPictures())
    }

    private fun blocksPictures(): Boolean {
        val flags = composeRule.activity.window.attributes.flags
        return flags and WindowManager.LayoutParams.FLAG_SECURE != 0
    }

    private fun setProtection(on: Boolean) =
        runBlocking {
            application.appContainer.settingsStore.updatePrivacySettings {
                it.copy(screenCaptureProtectionEnabled = on)
            }
        }

    private fun type(
        @StringRes label: Int,
        text: String,
    ) = composeRule
        .onNode(hasSetTextAction() and hasText(application.getString(label), substring = true))
        .performTextInput(text)

    private fun tapNewCustomer() =
        composeRule
            .onNodeWithContentDescription(application.getString(R.string.content_desc_new_customer))
            .performSemanticsAction(SemanticsActions.OnClick)
}
