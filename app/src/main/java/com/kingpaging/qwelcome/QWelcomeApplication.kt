package com.kingpaging.qwelcome

import android.app.Application
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.StartupCoordinator
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.data.replaceDamagedSettings
import com.kingpaging.qwelcome.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Application class for Hello by QKing, called Q Welcome up to version 2.7.3.
 *
 * Handles app-wide initialization including:
 * - Firebase Crashlytics configuration
 */
class QWelcomeApplication : Application() {
    val appContainer: AppContainer by lazy { AppContainer(this) }

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal val startupCoordinator by lazy {
        StartupCoordinator(
            scope = applicationScope,
            initialize = { protoDataStore.data.first() },
            replaceDamagedSettings = { replaceDamagedSettings(this) },
        )
    }

    override fun onCreate() {
        super.onCreate()
        startupCoordinator.retry()
        applicationScope.launch {
            try {
                QrCodeImageService(this@QWelcomeApplication).pruneExpiredShares()
            } catch (exception: SecurityException) {
                Log.w(TAG, "Failed to prune expired QR shares", exception)
            }
            appContainer.sharedFiles.pruneExpired()
        }

        // Keep collection disabled until the persisted preference is available.
        val crashlytics = FirebaseCrashlytics.getInstance()
        crashlytics.isCrashlyticsCollectionEnabled = false
        crashlytics.setCustomKey("app_version", BuildConfig.VERSION_NAME)
        crashlytics.setCustomKey("build_type", BuildConfig.BUILD_TYPE)
        applicationScope.launch {
            startupCoordinator.state.collectLatest { state ->
                if (state == AppStartupState.Ready) {
                    appContainer.settingsStore.privacySettingsFlow.collect { settings ->
                        crashlytics.isCrashlyticsCollectionEnabled =
                            !BuildConfig.DEBUG &&
                            settings.crashReportingEnabled
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "QWelcomeApplication"
    }
}
