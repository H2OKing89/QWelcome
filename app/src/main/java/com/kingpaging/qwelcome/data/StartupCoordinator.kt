package com.kingpaging.qwelcome.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface AppStartupState {
    data object Loading : AppStartupState

    data object Ready : AppStartupState

    data object Failed : AppStartupState
}

/** Gates feature collectors until persistence can be read. */
internal class StartupCoordinator(
    private val scope: CoroutineScope,
    private val initialize: suspend () -> Unit,
) {
    private val mutableState = MutableStateFlow<AppStartupState>(AppStartupState.Loading)
    val state = mutableState.asStateFlow()
    private var job: Job? = null

    // Every initialization failure must keep feature collectors gated behind the recovery UI.
    @Suppress("TooGenericExceptionCaught")
    fun retry() {
        if (job?.isActive == true) return
        mutableState.value = AppStartupState.Loading
        job =
            scope.launch {
                try {
                    initialize()
                    mutableState.value = AppStartupState.Ready
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    mutableState.value = AppStartupState.Failed
                }
            }
    }
}
