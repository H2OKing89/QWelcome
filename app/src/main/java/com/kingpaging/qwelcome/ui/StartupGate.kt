package com.kingpaging.qwelcome.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.data.StartupCoordinator

/** Shows [content] once the saved settings are open. Nothing may read or write them before. */
@Composable
internal fun StartupGate(
    startup: StartupCoordinator,
    content: @Composable () -> Unit,
) {
    val state by startup.state.collectAsStateWithLifecycle()
    if (state == AppStartupState.Ready) {
        content()
    } else {
        StartupRecoveryScreen(
            state = state,
            onRetry = startup::retry,
            onStartWithDefaults = startup::startWithDefaultSettings,
        )
    }
}
