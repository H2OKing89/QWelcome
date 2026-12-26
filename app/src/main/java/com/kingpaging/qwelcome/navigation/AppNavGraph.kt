package com.kingpaging.qwelcome.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.kingpaging.qwelcome.di.AppContainer
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.ui.CustomerIntakeRoute
import com.kingpaging.qwelcome.ui.export.ExportRoute
import com.kingpaging.qwelcome.ui.import_pkg.ImportRoute
import com.kingpaging.qwelcome.ui.settings.SettingsRoute
import com.kingpaging.qwelcome.ui.templates.AddTemplatesRoute
import com.kingpaging.qwelcome.ui.templates.SavedTemplate
import com.kingpaging.qwelcome.ui.templates.TemplateEditorRoute
import com.kingpaging.qwelcome.ui.templates.TemplateListRoute
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import com.kingpaging.qwelcome.viewmodel.factory.AppViewModelProvider
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportViewModel
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListViewModel

/**
 * Main navigation graph for the app using Jetpack Navigation Compose.
 *
 * Navigation flow:
 * - Main -> Settings -> Export/Import/TemplateList
 * - Main -> TemplateList (from template dropdown)
 * - Main and TemplateList -> AddTemplates
 *
 * Declare every destination with [screen]: on Back the old screen lies on top until it has faded out,
 * and without it a tap in that time would act on that old screen.
 *
 * Every back callback pops its own route. TalkBack and keyboards press buttons without touching, so a
 * plain popBackStack() on a second press would also remove the screen below and leave the app blank.
 */
@Suppress("LongMethod")
@Composable
fun AppNavGraph(
    navController: NavHostController,
    appContainer: AppContainer,
) {
    val slide = with(LocalDensity.current) { 24.dp.roundToPx() }
    NavHost(
        navController = navController,
        startDestination = Routes.Main,
        enterTransition = { arriveFrom(slide) },
        exitTransition = { fadeOut(tween(durationMillis = 60)) },
        popEnterTransition = { arriveFrom(-slide) },
        popExitTransition = { fadeOut(tween(durationMillis = 60)) },
    ) {
        screen<Routes.Main>(navController) {
            CustomerIntakeRoute(
                onOpenSettings = { navController.open(Routes.Settings) },
                onOpenTemplates = { navController.open(Routes.TemplateList) },
                onPasteTemplate = { navController.open(Routes.AddTemplates(fromClipboard = true)) },
            )
        }

        screen<Routes.Settings>(navController) {
            SettingsRoute(
                onBack = { navController.popBackStack<Routes.Settings>(inclusive = true) },
                onOpenExport = { navController.open(Routes.Export) },
                onOpenImport = { navController.open(Routes.Import) },
                onOpenTemplates = { navController.open(Routes.TemplateList) },
            )
        }

        screen<Routes.Export>(navController) {
            val exportViewModel: ExportViewModel = destinationViewModel(appContainer)
            ExportRoute(
                viewModel = exportViewModel,
                onBack = { navController.popBackStack<Routes.Export>(inclusive = true) },
            )
        }

        screen<Routes.Import>(navController) {
            val importViewModel: ImportViewModel = destinationViewModel(appContainer)
            ImportRoute(
                viewModel = importViewModel,
                addTemplatesViewModel = destinationViewModel(appContainer),
                onBack = { navController.popBackStack<Routes.Import>(inclusive = true) },
                onImportComplete = { navController.popBackStack<Routes.Import>(inclusive = true) },
            )
        }

        screen<Routes.TemplateList>(navController) { entry ->
            val templateListViewModel: TemplateListViewModel = destinationViewModel(appContainer)
            val customerIntakeViewModel = LocalCustomerIntakeViewModel.current
            val savedId by entry.savedStateHandle
                .getStateFlow<String?>(
                    KEY_SAVED_ID,
                    null,
                ).collectAsStateWithLifecycle()
            TemplateListRoute(
                viewModel = templateListViewModel,
                onBack = { navController.popBackStack<Routes.TemplateList>(inclusive = true) },
                onOpenEditor = navController::openEditor,
                onAddTemplates = { fromClipboard -> navController.open(Routes.AddTemplates(fromClipboard)) },
                onTemplateChosen = customerIntakeViewModel::recordUserActivity,
                saved =
                    remember(savedId) {
                        savedId?.let { SavedTemplate(it, entry.savedStateHandle[KEY_SAVED_IS_NEW] ?: false) }
                    },
                onSavedShown = { entry.savedStateHandle[KEY_SAVED_ID] = null },
            )
        }

        screen<Routes.AddTemplates>(navController) { entry ->
            val addTemplatesViewModel: AddTemplatesViewModel = destinationViewModel(appContainer)
            AddTemplatesRoute(
                viewModel = addTemplatesViewModel,
                fromClipboard = entry.toRoute<Routes.AddTemplates>().fromClipboard,
                onClose = { navController.popBackStack<Routes.AddTemplates>(inclusive = true) },
            )
        }

        screen<Routes.TemplateEditor>(navController) {
            // Required because the editor needs the NavBackStackEntry-scoped SavedStateHandle,
            // which the process-wide CompositionLocal cannot provide.
            val editorViewModel: TemplateEditorViewModel = destinationViewModel(appContainer)
            TemplateEditorRoute(
                viewModel = editorViewModel,
                onBack = { navController.popBackStack<Routes.TemplateEditor>(inclusive = true) },
                onSaved = { templateId, isNew ->
                    // The library is not on screen yet, so it finds this when it comes back.
                    navController.previousBackStackEntry?.savedStateHandle?.let {
                        it[KEY_SAVED_IS_NEW] = isNew
                        it[KEY_SAVED_ID] = templateId
                    }
                },
            )
        }
    }
}

private const val KEY_SAVED_ID = "savedTemplateId"
private const val KEY_SAVED_IS_NEW = "savedTemplateIsNew"

/** The new screen is in place after 200 ms and starts to show while the old one is still fading out. */
private fun arriveFrom(offset: Int): EnterTransition =
    fadeIn(tween(durationMillis = 140, delayMillis = 40, easing = LinearOutSlowInEasing)) +
        slideInHorizontally(tween(durationMillis = 200, easing = LinearOutSlowInEasing)) { offset }

/** A destination whose screen stops taking touches as soon as it is left. Use it for every new screen too. */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    navController: NavController,
    noinline content: @Composable (NavBackStackEntry) -> Unit,
) = composable<T> { entry ->
    Box(Modifier.fillMaxSize().ignoreTouchesOnceLeft(navController, entry)) { content(entry) }
}

/**
 * Swallows every touch, also of a finger that is already down, once [entry] is no longer the current one.
 * Asks the back stack and not the transition, which turns to PostExit only a frame or two after Back.
 * While Back is swiped but not finished, the screen is still current and keeps working.
 */
private fun Modifier.ignoreTouchesOnceLeft(
    navController: NavController,
    entry: NavBackStackEntry,
) = pointerInput(navController, entry.id) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (navController.currentBackStackEntry?.id != entry.id) event.changes.forEach { it.consume() }
        }
    }
}

/** Opens [route] once, even when its button is tapped twice. */
private fun NavHostController.open(route: Any) = navigate(route) { launchSingleTop = true }

/**
 * Opens the editor once for the same template. An editor that is already open for another one is
 * not reused, because its ViewModel would keep editing the template it was opened with.
 */
private fun NavHostController.openEditor(templateId: String) {
    val openTemplateId =
        currentBackStackEntry
            ?.takeIf { it.destination.hasRoute<Routes.TemplateEditor>() }
            ?.toRoute<Routes.TemplateEditor>()
            ?.templateId
    navigate(Routes.TemplateEditor(templateId)) { launchSingleTop = openTemplateId == templateId }
}

@Composable
private inline fun <reified VM : ViewModel> destinationViewModel(appContainer: AppContainer): VM {
    val factory = remember(appContainer) { AppViewModelProvider(appContainer) }
    return viewModel(factory = factory)
}
