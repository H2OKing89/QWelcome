package com.kingpaging.qwelcome.ui.export

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.ui.EventEmission
import com.kingpaging.qwelcome.ui.components.failed
import com.kingpaging.qwelcome.ui.components.worked
import com.kingpaging.qwelcome.viewmodel.export.ExportEvent
import com.kingpaging.qwelcome.viewmodel.export.ExportType
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import kotlinx.coroutines.flow.map

@Suppress("CyclomaticComplexMethod", "FunctionNaming", "LongMethod")
@Composable
fun ExportRoute(
    viewModel: ExportViewModel,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val eventEmission by remember(viewModel) {
        viewModel.events.map(::EventEmission)
    }.collectAsStateWithLifecycle(initialValue = null)

    val saveFileLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri == null) {
                viewModel.onFileSaveCancelled()
            } else {
                viewModel.savePendingFileExport(uri)
            }
        }

    LaunchedEffect(eventEmission) {
        val event = eventEmission?.event ?: return@LaunchedEffect
        try {
            when (event) {
                is ExportEvent.ExportSuccess -> Unit
                is ExportEvent.ExportError -> {
                    haptic.failed()
                    val message = event.message ?: resources.getString(R.string.error_export_failed)
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
                is ExportEvent.ShareReady -> {
                    val typeName = resources.getString(event.type.labelRes())
                    navigator.shareFile(
                        uri = event.uri,
                        mimeType = "application/json",
                        fileName = event.fileName,
                        subject = resources.getString(R.string.subject_qwelcome_export, typeName),
                    )
                }
                is ExportEvent.RequestFileSave -> saveFileLauncher.launch(event.suggestedName)
                is ExportEvent.FileSaved -> {
                    haptic.worked()
                    val typeName = resources.getString(event.type.labelRes())
                    Toast
                        .makeText(
                            context,
                            resources.getString(R.string.toast_type_saved, typeName),
                            Toast.LENGTH_SHORT,
                        ).show()
                }
                is ExportEvent.FileSaveFailed -> {
                    haptic.failed()
                    Toast.makeText(context, R.string.toast_failed_save_file, Toast.LENGTH_LONG).show()
                }
            }
        } finally {
            viewModel.clearReplayedEvent()
        }
    }

    ExportScreen(
        uiState = uiState,
        actions =
            ExportActions(
                onBack = onBack,
                onFullBackupRequested = viewModel::exportFullBackup,
                onShareRequested = viewModel::onShareRequested,
                onSaveToFileRequested = viewModel::onSaveToFileRequested,
            ),
    )
}

private fun ExportType.labelRes(): Int =
    when (this) {
        ExportType.FULL_BACKUP -> R.string.export_type_full_backup
    }
