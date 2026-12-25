package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.ui.components.CyberpunkBackdrop

@Composable
internal fun StartupRecoveryScreen(
    state: AppStartupState,
    onRetry: () -> Unit,
    onStartWithDefaults: () -> Unit,
) {
    var confirmDefaults by rememberSaveable { mutableStateOf(false) }
    val settingsDamaged = (state as? AppStartupState.Failed)?.settingsDamaged == true

    RecoveryViewport {
        if (state == AppStartupState.Loading) {
            CircularProgressIndicator()
            Text(stringResource(R.string.startup_loading))
        } else if (state is AppStartupState.Failed) {
            Text(stringResource(R.string.startup_failed_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(if (settingsDamaged) R.string.startup_damaged_body else R.string.startup_failed_body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.startup_retry))
            }
            if (settingsDamaged) {
                TextButton(onClick = { confirmDefaults = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.startup_use_defaults))
                }
            }
        }
    }
    if (confirmDefaults && settingsDamaged) {
        ConfirmDefaultSettings(
            onDismiss = { confirmDefaults = false },
            onContinue = {
                confirmDefaults = false
                onStartWithDefaults()
            },
        )
    }
}

@Composable
private fun ConfirmDefaultSettings(
    onDismiss: () -> Unit,
    onContinue: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.startup_confirm_title)) },
        text = {
            Text(
                stringResource(R.string.startup_confirm_body),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = onContinue) { Text(stringResource(R.string.startup_confirm_continue)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.startup_cancel)) }
        },
    )
}

@Composable
private fun RecoveryViewport(content: @Composable ColumnScope.() -> Unit) {
    CyberpunkBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}
