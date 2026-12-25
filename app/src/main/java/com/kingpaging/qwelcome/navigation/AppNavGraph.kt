package com.kingpaging.qwelcome.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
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
import com.kingpaging.qwelcome.ui.templates.TemplateEditorRoute
import com.kingpaging.qwelcome.ui.templates.TemplateListRoute
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import com.kingpaging.qwelcome.viewmodel.factory.AppViewModelProvider
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListViewModel

/**
 * Main navigation graph for the app using Jetpack Navigation Compose.
 *
 * Navigation flow:
 * - Main -> Settings -> Export/Import/TemplateList
 * - Main -> TemplateList (from template dropdown)
 *
 * Every back callback pops its own route. A screen that is fading out still takes taps, so a plain
 * popBackStack() on a second tap would also remove the screen below it and leave the app blank.
 */
@Composable
fun AppNavGraph(
    navController: NavHostController,
    appContainer: AppContainer,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.Main,
    ) {
        composable<Routes.Main> {
            CustomerIntakeRoute(
                onOpenSettings = { navController.open(Routes.Settings) },
                onOpenTemplates = { navController.open(Routes.TemplateList) },
            )
        }

        composable<Routes.Settings> {
            SettingsRoute(
                onBack = { navController.popBackStack<Routes.Settings>(inclusive = true) },
                onOpenExport = { navController.open(Routes.Export) },
                onOpenImport = { navController.open(Routes.Import) },
                onOpenTemplates = { navController.open(Routes.TemplateList) },
            )
        }

        composable<Routes.Export> {
            val exportViewModel: ExportViewModel = destinationViewModel(appContainer)
            ExportRoute(
                viewModel = exportViewModel,
                onBack = { navController.popBackStack<Routes.Export>(inclusive = true) },
            )
        }

        composable<Routes.Import> {
            val importViewModel: ImportViewModel = destinationViewModel(appContainer)
            ImportRoute(
                viewModel = importViewModel,
                onBack = { navController.popBackStack<Routes.Import>(inclusive = true) },
                onImportComplete = { navController.popBackStack<Routes.Import>(inclusive = true) },
            )
        }

        composable<Routes.TemplateList> {
            val templateListViewModel: TemplateListViewModel = destinationViewModel(appContainer)
            val customerIntakeViewModel = LocalCustomerIntakeViewModel.current
            TemplateListRoute(
                viewModel = templateListViewModel,
                onBack = { navController.popBackStack<Routes.TemplateList>(inclusive = true) },
                onOpenEditor = navController::openEditor,
                onTemplateChosen = customerIntakeViewModel::recordUserActivity,
            )
        }

        composable<Routes.TemplateEditor> {
            // Required because the editor needs the NavBackStackEntry-scoped SavedStateHandle,
            // which the process-wide CompositionLocal cannot provide.
            val editorViewModel: TemplateEditorViewModel = destinationViewModel(appContainer)
            TemplateEditorRoute(
                viewModel = editorViewModel,
                onBack = { navController.popBackStack<Routes.TemplateEditor>(inclusive = true) },
            )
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
