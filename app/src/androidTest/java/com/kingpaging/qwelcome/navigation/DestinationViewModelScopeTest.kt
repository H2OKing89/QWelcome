package com.kingpaging.qwelcome.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.QWelcomeApplication
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.NEW_TEMPLATE_ID
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.di.AppContainer
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalSettingsViewModel
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import com.kingpaging.qwelcome.viewmodel.factory.AppViewModelProvider
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportViewModel
import com.kingpaging.qwelcome.viewmodel.settings.SettingsViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DestinationViewModelScopeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var application: QWelcomeApplication
    private lateinit var appContainer: AppContainer
    private lateinit var navController: NavHostController

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        appContainer = application.appContainer

        composeRule.setContent {
            val factory = remember(appContainer) { AppViewModelProvider(appContainer) }
            val customerIntakeViewModel: CustomerIntakeViewModel = viewModel(factory = factory)
            val settingsViewModel: SettingsViewModel = viewModel(factory = factory)
            val templateSelectionViewModel: TemplateSelectionViewModel = viewModel(factory = factory)
            val controller = rememberNavController()

            SideEffect {
                navController = controller
            }

            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalCustomerIntakeViewModel provides customerIntakeViewModel,
                    LocalSettingsViewModel provides settingsViewModel,
                    LocalTemplateSelectionViewModel provides templateSelectionViewModel,
                    LocalNavigator provides FakeNavigator(),
                ) {
                    AppNavGraph(
                        navController = controller,
                        appContainer = appContainer,
                    )
                }
            }
        }
    }

    @Test
    fun importDestination_recreatesViewModelOnReopen() {
        navigateTo(Routes.Import)
        val firstViewModel = currentImportViewModel()

        returnToMain()
        navigateTo(Routes.Import)
        val secondViewModel = currentImportViewModel()

        assertNotSame(firstViewModel, secondViewModel)
    }

    @Test
    fun exportDestination_recreatesViewModelOnReopen() {
        navigateTo(Routes.Export)
        val firstViewModel = currentExportViewModel()

        returnToMain()
        navigateTo(Routes.Export)
        val secondViewModel = currentExportViewModel()

        assertNotSame(firstViewModel, secondViewModel)
    }

    @Test
    fun templateListDestination_retainsViewModelAfterEditorReturns() {
        navigateTo(Routes.TemplateList)
        val firstViewModel = currentTemplateListViewModel()

        navigateTo(Routes.TemplateEditor(NEW_TEMPLATE_ID))
        returnToPreviousDestination()
        val returnedViewModel = currentTemplateListViewModel()

        assertSame(firstViewModel, returnedViewModel)
    }

    @Test
    fun templateListDestination_recreatesViewModelOnReopen() {
        navigateTo(Routes.TemplateList)
        val firstViewModel = currentTemplateListViewModel()

        returnToPreviousDestination()
        navigateTo(Routes.TemplateList)
        val secondViewModel = currentTemplateListViewModel()

        assertNotSame(firstViewModel, secondViewModel)
    }

    @Test
    fun twoQuickBackTaps_fromSettings_stopAtTheIntakeForm() {
        navigateTo(Routes.Settings)

        tapBackArrowTwice()

        assertCurrentDestination<Routes.Main>()
    }

    @Test
    fun twoQuickBackTaps_fromTemplates_stopAtTheIntakeForm() {
        navigateTo(Routes.TemplateList)

        tapBackArrowTwice()

        assertCurrentDestination<Routes.Main>()
    }

    @Test
    fun twoQuickBackTaps_fromExport_stopAtSettings() {
        navigateTo(Routes.Settings)
        navigateTo(Routes.Export)

        tapBackArrowTwice()

        assertCurrentDestination<Routes.Settings>()
    }

    @Test
    fun twoQuickBackTaps_fromImport_stopAtSettings() {
        navigateTo(Routes.Settings)
        navigateTo(Routes.Import)

        tapBackArrowTwice()

        assertCurrentDestination<Routes.Settings>()
    }

    @Test
    fun twoQuickTapsOnSettings_openItOnce() {
        tapTwice(SETTINGS_BUTTON, gapMillis = ONE_FRAME_MILLIS)
        assertCurrentDestination<Routes.Settings>()

        composeRule.onNodeWithContentDescription(BACK_ARROW).performClick()

        assertCurrentDestination<Routes.Main>()
    }

    @Test
    fun backPressedTwiceWithoutTouch_leavesOneScreenOnly() {
        navigateTo(Routes.TemplateList)
        navigateTo(Routes.TemplateEditor(NEW_TEMPLATE_ID))
        pressTwiceWithoutTouch(BACK_ARROW)
        assertCurrentDestination<Routes.TemplateList>()
        pressTwiceWithoutTouch(BACK_ARROW)
        assertCurrentDestination<Routes.Main>()

        navigateTo(Routes.Settings)
        navigateTo(Routes.Export)
        pressTwiceWithoutTouch(BACK_ARROW)
        assertCurrentDestination<Routes.Settings>()
        navigateTo(Routes.Import)
        pressTwiceWithoutTouch(BACK_ARROW)
        assertCurrentDestination<Routes.Settings>()
        pressTwiceWithoutTouch(BACK_ARROW)
        assertCurrentDestination<Routes.Main>()
    }

    @Test
    fun screensOpenedTwiceWithoutTouch_openOnce() {
        pressTwiceWithoutTouch(SETTINGS_BUTTON)
        assertCurrentDestination<Routes.Settings>()
        returnToPreviousDestination()
        assertCurrentDestination<Routes.Main>()

        navigateTo(Routes.TemplateList)
        composeRule.onNodeWithContentDescription(ADD_TEMPLATE_BUTTON).performClick()
        pressTwiceWithoutTouch(composeRule.onNodeWithText(WRITE_TEMPLATE_ENTRY))
        assertCurrentDestination<Routes.TemplateEditor>()
        returnToPreviousDestination()
        assertCurrentDestination<Routes.TemplateList>()
    }

    @Test
    fun templateJustCreated_isPutToUseWithOneTap() =
        withTwoSavedTemplates {
            navigateTo(Routes.TemplateList)
            // The search does not find the new name, so it has to make room for it.
            composeRule.onNode(hasSetTextAction()).performTextInput(OTHER_TEMPLATE.name)
            navigateTo(Routes.TemplateEditor(NEW_TEMPLATE_ID))
            val name = "Just created"
            composeRule.onNode(hasSetTextAction()).performTextInput(name)
            composeRule.onNodeWithContentDescription(application.getString(R.string.action_create)).performClick()

            val useNow = composeRule.onAllNodesWithText(application.getString(R.string.action_use_now))
            composeRule.waitUntil(timeoutMillis = 5_000) { useNow.fetchSemanticsNodes().size == 1 }
            assertCurrentDestination<Routes.TemplateList>()
            composeRule.onNodeWithText(name).assertIsDisplayed()
            useNow.onFirst().performClick()

            val inUse = application.getString(R.string.toast_template_active, name)
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(inUse).fetchSemanticsNodes().size == 1
            }
            assertEquals(name, runBlocking { appContainer.settingsStore.getActiveTemplate().name })

            // Changing the one in use counts at once, so there is nothing to offer.
            navigateTo(Routes.TemplateEditor(runBlocking { appContainer.settingsStore.getActiveTemplate().id }))
            composeRule.onNode(hasSetTextAction()).performTextInput("!")
            composeRule.onNodeWithContentDescription(application.getString(R.string.action_save)).performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Updated: ", substring = true).fetchSemanticsNodes().size == 1
            }
            useNow.assertCountEquals(0)
        }

    @Test
    fun tapAfterBackFromTemplates_neverChangesTheMessageInUse() =
        withTwoSavedTemplates {
            for (delayMillis in TAP_DELAYS_MILLIS) {
                navigateTo(Routes.TemplateList)
                val otherCard = centerOfOtherTemplateCard()

                pressBackAndTap(otherCard, delayMillis)

                assertCurrentDestination<Routes.Main>()
                assertEquals("tap $delayMillis ms after Back", TEMPLATE_IN_USE.id, activeTemplateId())
            }
        }

    @Test
    fun tapAfterBackFromSettings_neverOpensTheRowThatWasThere() {
        for (delayMillis in TAP_DELAYS_MILLIS) {
            navigateTo(Routes.Settings)
            val templatesRow = composeRule.onNodeWithText(TEMPLATES_ROW).center()

            pressBackAndTap(templatesRow, delayMillis)

            assertCurrentDestination<Routes.Main>()
        }
    }

    @Test
    fun tapAfterBack_isIgnoredWhileTheScreensChangeAndThenWorksOnTheForm() {
        val settingsButton = composeRule.onNodeWithContentDescription(SETTINGS_BUTTON).center()

        navigateTo(Routes.TemplateList)
        pressBackAndTap(settingsButton, delayMillis = 100L)
        assertCurrentDestination<Routes.Main>()

        navigateTo(Routes.TemplateList)
        pressBackAndTap(settingsButton, delayMillis = 300L)
        assertCurrentDestination<Routes.Settings>()
    }

    @Test
    fun fingerLiftedAfterBack_doesNotChooseTheMessageUnderIt() =
        withTwoSavedTemplates {
            navigateTo(Routes.TemplateList)
            val otherCard = centerOfOtherTemplateCard()

            composeRule.mainClock.autoAdvance = false
            composeRule.onRoot().performTouchInput { down(otherCard) }
            pressBack()
            composeRule.mainClock.advanceTimeBy(100L)
            composeRule.onRoot().performTouchInput { up() }
            composeRule.mainClock.autoAdvance = true
            composeRule.waitForIdle()

            assertCurrentDestination<Routes.Main>()
            assertEquals(TEMPLATE_IN_USE.id, activeTemplateId())
        }

    private fun pressBackAndTap(
        position: Offset,
        delayMillis: Long,
    ) {
        composeRule.mainClock.autoAdvance = false
        pressBack()
        composeRule.mainClock.advanceTimeBy(delayMillis)
        composeRule.onRoot().performTouchInput { click(position) }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private fun pressBack() = composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

    /** As TalkBack and keyboards do it. Touches would not get here twice, because a screen that was left ignores them. */
    private fun pressTwiceWithoutTouch(contentDescription: String) =
        pressTwiceWithoutTouch(composeRule.onNodeWithContentDescription(contentDescription))

    private fun pressTwiceWithoutTouch(button: SemanticsNodeInteraction) {
        val press =
            button
                .fetchSemanticsNode()
                .config[SemanticsActions.OnClick]
                .action
        composeRule.mainClock.autoAdvance = false
        repeat(2) {
            composeRule.runOnUiThread { checkNotNull(press)() }
            composeRule.mainClock.advanceTimeBy(100L)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    /** Runs [test] with two messages and puts the settings of the test app back afterwards. */
    private fun withTwoSavedTemplates(test: () -> Unit) {
        val original = runBlocking { application.protoDataStore.data.first() }
        try {
            runBlocking {
                application.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
                appContainer.settingsStore.saveTemplates(listOf(TEMPLATE_IN_USE, OTHER_TEMPLATE))
                appContainer.settingsStore.setActiveTemplate(TEMPLATE_IN_USE.id)
            }
            test()
        } finally {
            runBlocking { application.protoDataStore.updateData { original } }
        }
    }

    /** Asks with a write, because writes wait for each other: a choice that was just tapped is saved by then. */
    private fun activeTemplateId(): String =
        runBlocking { application.protoDataStore.updateData { it } }.activeTemplateId

    /** The library reads the saved messages after it has opened. */
    private fun centerOfOtherTemplateCard(): Offset {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithContentDescription(OTHER_TEMPLATE_CARD).fetchSemanticsNodes().isNotEmpty()
        }
        return composeRule.onNodeWithContentDescription(OTHER_TEMPLATE_CARD).center()
    }

    private fun SemanticsNodeInteraction.center(): Offset = fetchSemanticsNode().boundsInRoot.center

    /** The leaving screen stays on top while it fades, so both taps land at its arrow. */
    private fun tapBackArrowTwice() = tapTwice(BACK_ARROW, gapMillis = 100L)

    private fun tapTwice(
        contentDescription: String,
        gapMillis: Long,
    ) {
        val position = composeRule.onNodeWithContentDescription(contentDescription).center()
        composeRule.mainClock.autoAdvance = false
        repeat(2) {
            composeRule.onRoot().performTouchInput { click(position) }
            composeRule.mainClock.advanceTimeBy(gapMillis)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private inline fun <reified T : Any> assertCurrentDestination() {
        composeRule.runOnIdle {
            assertTrue(checkNotNull(navController.currentDestination).hasRoute<T>())
        }
    }

    private fun navigateTo(route: Any) {
        composeRule.runOnIdle {
            navController.navigate(route)
        }
        composeRule.waitForIdle()
    }

    private fun returnToMain() {
        returnToPreviousDestination()
    }

    private fun returnToPreviousDestination() {
        composeRule.runOnIdle {
            check(navController.popBackStack())
        }
        composeRule.waitForIdle()
    }

    private fun currentImportViewModel(): ImportViewModel {
        lateinit var viewModel: ImportViewModel
        composeRule.runOnIdle {
            viewModel =
                ViewModelProvider(
                    checkNotNull(navController.currentBackStackEntry),
                    AppViewModelProvider(appContainer),
                )[ImportViewModel::class.java]
        }
        return viewModel
    }

    private fun currentTemplateListViewModel(): TemplateListViewModel {
        lateinit var viewModel: TemplateListViewModel
        composeRule.runOnIdle {
            viewModel =
                ViewModelProvider(
                    checkNotNull(navController.currentBackStackEntry),
                    AppViewModelProvider(appContainer),
                )[TemplateListViewModel::class.java]
        }
        return viewModel
    }

    private fun currentExportViewModel(): ExportViewModel {
        lateinit var viewModel: ExportViewModel
        composeRule.runOnIdle {
            viewModel =
                ViewModelProvider(
                    checkNotNull(navController.currentBackStackEntry),
                    AppViewModelProvider(appContainer),
                )[ExportViewModel::class.java]
        }
        return viewModel
    }
}

private const val ONE_FRAME_MILLIS = 16L

// Written out because these tests also run on the shrunk build, which has no R class to read them from.
private const val BACK_ARROW = "Back"
private const val SETTINGS_BUTTON = "Settings"
private const val ADD_TEMPLATE_BUTTON = "Add a template"
private const val WRITE_TEMPLATE_ENTRY = "Write a new template"
private const val TEMPLATES_ROW = "Message templates"

private val TAP_DELAYS_MILLIS = listOf(100L, 300L, 500L)
private val TEMPLATE_IN_USE = savedTemplate("First message")
private val OTHER_TEMPLATE = savedTemplate("Second message")
private const val OTHER_TEMPLATE_CARD = "Use Second message"

private fun savedTemplate(name: String) = Template.create(name, "Hello {{ customer_name }}, network {{ ssid }}.")
