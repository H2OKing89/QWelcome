package com.kingpaging.qwelcome.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.QWelcomeApplication
import com.kingpaging.qwelcome.data.NEW_TEMPLATE_ID
import com.kingpaging.qwelcome.di.AppContainer
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalSettingsViewModel
import com.kingpaging.qwelcome.di.LocalSoundPlayer
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeSoundPlayer
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import com.kingpaging.qwelcome.viewmodel.factory.AppViewModelProvider
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportViewModel
import com.kingpaging.qwelcome.viewmodel.settings.SettingsViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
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

    private lateinit var appContainer: AppContainer
    private lateinit var navController: NavHostController

    @Before
    fun setUp() {
        val application = ApplicationProvider.getApplicationContext<QWelcomeApplication>()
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
                    LocalSoundPlayer provides FakeSoundPlayer(),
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
    fun twoQuickTapsOnNewTemplate_openOneEditor() {
        navigateTo(Routes.TemplateList)

        tapTwice(NEW_TEMPLATE_BUTTON, gapMillis = ONE_FRAME_MILLIS)
        assertCurrentDestination<Routes.TemplateEditor>()
        returnToPreviousDestination()

        assertCurrentDestination<Routes.TemplateList>()
    }

    /** The leaving screen stays on top while it fades, so both taps land on the same arrow. */
    private fun tapBackArrowTwice() = tapTwice(BACK_ARROW, gapMillis = 100L)

    private fun tapTwice(
        contentDescription: String,
        gapMillis: Long,
    ) {
        val position =
            composeRule
                .onNodeWithContentDescription(contentDescription)
                .fetchSemanticsNode()
                .boundsInRoot
                .center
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
private const val NEW_TEMPLATE_BUTTON = "New template"
