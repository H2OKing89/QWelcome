package com.kingpaging.qwelcome

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.di.AppContainer
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalSettingsViewModel
import com.kingpaging.qwelcome.di.LocalSoundPlayer
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.navigation.AndroidNavigator
import com.kingpaging.qwelcome.navigation.AppNavGraph
import com.kingpaging.qwelcome.navigation.Navigator
import com.kingpaging.qwelcome.ui.StartupRecoveryScreen
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.SoundManager
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.factory.AppViewModelProvider
import com.kingpaging.qwelcome.viewmodel.settings.SettingsViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel

class MainActivity : ComponentActivity() {
    private lateinit var navigator: Navigator
    private val appContainer: AppContainer
        get() = (application as QWelcomeApplication).appContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        // Install splash screen before super.onCreate()
        installSplashScreen()

        super.onCreate(savedInstanceState)

        navigator = AndroidNavigator(applicationContext)

        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        // The form shows a customer's Wi-Fi password, so keep it off the card in Recents.
        // Screenshots stay under the user's control, see ScreenCaptureProtection.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        setContent {
            val startup = (application as QWelcomeApplication).startupCoordinator
            val startupState by startup.state.collectAsStateWithLifecycle()
            if (startupState != AppStartupState.Ready) {
                CyberpunkTheme {
                    StartupRecoveryScreen(
                        state = startupState,
                        onRetry = startup::retry,
                        onContinueWithoutTemplates = startup::continueWithoutLegacyTemplates,
                    )
                }
                return@setContent
            }
            val appViewModelFactory = remember(appContainer) { AppViewModelProvider(appContainer) }

            // Create ViewModels at Activity level for proper scoping
            val customerIntakeViewModel = checkedIntakeViewModel(appViewModelFactory)
            val settingsViewModel: SettingsViewModel =
                viewModel(
                    factory = appViewModelFactory,
                )
            val templateSelectionViewModel: TemplateSelectionViewModel =
                viewModel(
                    factory = appViewModelFactory,
                )
            ScreenCaptureProtection(settingsViewModel, customerIntakeViewModel)

            // Navigation controller for Jetpack Navigation Compose
            val navController = rememberNavController()

            // Theme follows system setting automatically
            CyberpunkTheme {
                // Provide ViewModels and Navigator via CompositionLocal for easier testing
                CompositionLocalProvider(
                    LocalCustomerIntakeViewModel provides customerIntakeViewModel,
                    LocalSettingsViewModel provides settingsViewModel,
                    LocalTemplateSelectionViewModel provides templateSelectionViewModel,
                    LocalSoundPlayer provides SoundManager,
                    LocalNavigator provides navigator,
                ) {
                    // Connect ViewModel lifecycle methods for auto-clear security feature
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer =
                            LifecycleEventObserver { _, event ->
                                when (event) {
                                    // ON_RESUME waits while a share sheet is still in front of the
                                    // form, and old details would show behind it until then.
                                    Lifecycle.Event.ON_START -> customerIntakeViewModel.checkInactivityTimeout()
                                    Lifecycle.Event.ON_PAUSE -> customerIntakeViewModel.onPause()
                                    Lifecycle.Event.ON_RESUME -> customerIntakeViewModel.onResume()
                                    else -> {}
                                }
                            }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    // Use Jetpack Navigation Compose for screen management
                    AppNavGraph(
                        navController = navController,
                        appContainer = appContainer,
                    )
                }
            }
        }
    }

    /**
     * Blocks pictures of the app when the setting asks for it. Before Android 13 the card in Recents is
     * such a picture too, so a form with customer details blocks them as well. That cannot wait until
     * the app is left, because Android takes the picture for the card before it tells the app.
     */
    @Composable
    private fun ScreenCaptureProtection(
        settingsViewModel: SettingsViewModel,
        customerIntakeViewModel: CustomerIntakeViewModel,
    ) {
        val privacySettings by settingsViewModel.privacySettings.collectAsStateWithLifecycle()
        val form = customerIntakeViewModel.uiState.collectAsStateWithLifecycle()
        val hasCustomerData by remember(form) { derivedStateOf { form.value.hasCustomerData } }
        val switchedOn = privacySettings?.screenCaptureProtectionEnabled
        val hidesForm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && hasCustomerData
        LaunchedEffect(switchedOn, hidesForm) {
            if (switchedOn == true || hidesForm) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else if (switchedOn != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

/**
 * The intake ViewModel without details past the privacy limit. When the phone was turned or changed
 * theme in the background, a new screen gets the old ViewModel and reads its details before the
 * ON_START check above runs.
 */
@Composable
internal fun checkedIntakeViewModel(factory: ViewModelProvider.Factory): CustomerIntakeViewModel {
    val viewModel: CustomerIntakeViewModel = viewModel(factory = factory)
    return remember(viewModel) { viewModel.also { it.checkInactivityTimeout() } }
}
