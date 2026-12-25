package com.kingpaging.qwelcome.data

import android.util.Log
import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "StartupCoordinator"

internal sealed interface AppStartupState {
    data object Loading : AppStartupState

    data object Ready : AppStartupState

    /** Only damaged content may be replaced. After any other error the file can still be healthy. */
    data class Failed(
        val settingsDamaged: Boolean,
    ) : AppStartupState
}

/** Gates feature collectors until persistence can be read. */
internal class StartupCoordinator(
    private val scope: CoroutineScope,
    private val initialize: suspend () -> Unit,
    private val replaceDamagedSettings: suspend () -> Unit,
) {
    private val mutableState = MutableStateFlow<AppStartupState>(AppStartupState.Loading)
    val state = mutableState.asStateFlow()
    private var job: Job? = null

    fun retry() = start(replaceSettings = false)

    fun startWithDefaultSettings() {
        if ((state.value as? AppStartupState.Failed)?.settingsDamaged == true) start(replaceSettings = true)
    }

    // Every initialization failure must keep feature collectors gated behind the recovery UI.
    @Suppress("TooGenericExceptionCaught")
    private fun start(replaceSettings: Boolean) {
        if (job?.isActive == true) return
        mutableState.value = AppStartupState.Loading
        job =
            scope.launch {
                try {
                    if (replaceSettings) replaceDamagedSettings()
                    initialize()
                    mutableState.value = AppStartupState.Ready
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    Log.e(TAG, "Cannot open the saved settings", exception)
                    mutableState.value =
                        AppStartupState.Failed(settingsDamaged = exception is CorruptionException)
                }
            }
    }
}
