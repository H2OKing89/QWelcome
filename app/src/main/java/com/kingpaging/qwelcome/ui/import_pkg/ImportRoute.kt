@file:Suppress("PackageNaming")

package com.kingpaging.qwelcome.ui.import_pkg

import android.content.res.Resources
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MAX_IMPORT_SIZE_BYTES
import com.kingpaging.qwelcome.data.formatBytesAsMb
import com.kingpaging.qwelcome.ui.EventEmission
import com.kingpaging.qwelcome.ui.components.failed
import com.kingpaging.qwelcome.ui.components.worked
import com.kingpaging.qwelcome.ui.templates.AddTemplatesScreen
import com.kingpaging.qwelcome.ui.templates.TEMPLATE_FILE_TYPES
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportEvent
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportStep
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportViewModel
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesUiState
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

@Suppress("CyclomaticComplexMethod", "FunctionNaming", "LongMethod", "TooGenericExceptionCaught")
@Composable
fun ImportRoute(
    viewModel: ImportViewModel,
    addTemplatesViewModel: AddTemplatesViewModel,
    onBack: () -> Unit,
    onImportComplete: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val clipboardManager = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val maxImportSizeLabel = remember { formatBytesAsMb(MAX_IMPORT_SIZE_BYTES.toLong()) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val eventEmission by remember(viewModel) {
        viewModel.events.map(::EventEmission)
    }.collectAsStateWithLifecycle(initialValue = null)

    val filePickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val json =
                            withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                                    readUtf8TextWithLimit(inputStream, MAX_IMPORT_SIZE_BYTES)
                                }
                            }
                        withContext(Dispatchers.Main) {
                            if (json != null) {
                                viewModel.onJsonContentReceived(json)
                            } else {
                                haptic.failed()
                                showToast(context, R.string.toast_could_not_open_file)
                            }
                        }
                    } catch (exception: InputTooLargeException) {
                        Log.w(TAG, "Import input exceeds size limit", exception)
                        withContext(Dispatchers.Main) {
                            haptic.failed()
                            showToast(
                                context,
                                resources.getString(R.string.toast_import_too_large, maxImportSizeLabel),
                            )
                        }
                    } catch (exception: SecurityException) {
                        Log.w(TAG, "File permission denied", exception)
                        withContext(Dispatchers.Main) {
                            haptic.failed()
                            showToast(context, R.string.toast_permission_denied_read)
                        }
                    } catch (exception: IOException) {
                        Log.w(TAG, "File read error", exception)
                        val detail = exception.message ?: exception.javaClass.simpleName
                        withContext(Dispatchers.Main) {
                            haptic.failed()
                            showToast(context, resources.getString(R.string.toast_error_reading_file, detail))
                        }
                    } catch (exception: Exception) {
                        Log.e(TAG, "Unexpected file error", exception)
                        val detail = exception.message ?: exception.javaClass.simpleName
                        withContext(Dispatchers.Main) {
                            haptic.failed()
                            showToast(context, resources.getString(R.string.toast_unexpected_error, detail))
                        }
                    }
                }
            }
        }

    LaunchedEffect(eventEmission) {
        val event = eventEmission?.event ?: return@LaunchedEffect
        try {
            when (event) {
                is ImportEvent.ImportSuccess -> {
                    haptic.worked()
                    showToast(context, importSuccessMessage(resources, event))
                }
                is ImportEvent.ImportFailed -> {
                    haptic.failed()
                    showToast(context, event.message)
                }
                is ImportEvent.ImportRejected -> haptic.failed()
                is ImportEvent.RequestFileOpen -> filePickerLauncher.launch(TEMPLATE_FILE_TYPES)
            }
        } finally {
            viewModel.clearReplayedEvent()
        }
    }

    val shared = uiState.step as? ImportStep.Shared
    LaunchedEffect(shared) { shared?.let { addTemplatesViewModel.show(it.read) } }
    if (shared != null) {
        val addUiState by addTemplatesViewModel.uiState.collectAsStateWithLifecycle()
        AddTemplatesScreen(
            uiState = addUiState,
            isFile = true,
            onRetry = null,
            onChooseReplace = addTemplatesViewModel::chooseReplace,
            onConfirm = addTemplatesViewModel::confirm,
            onClose = { if (addUiState is AddTemplatesUiState.Added) onImportComplete() else viewModel.reset() },
            results = addTemplatesViewModel.results,
        )
        return
    }

    ImportScreen(
        uiState = uiState,
        onBack = onBack,
        onImportComplete = onImportComplete,
        onOpenFile = viewModel::onOpenFileRequest,
        onPaste = {
            scope.launch {
                try {
                    val clipData = clipboardManager.getClipEntry()?.clipData
                    val text =
                        clipData
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                    when {
                        text.isNullOrBlank() -> {
                            haptic.failed()
                            Toast.makeText(context, R.string.toast_clipboard_empty, Toast.LENGTH_SHORT).show()
                        }
                        exceedsImportLimit(text, MAX_IMPORT_SIZE_BYTES) -> {
                            haptic.failed()
                            showToast(
                                context,
                                resources.getString(R.string.toast_import_too_large, maxImportSizeLabel),
                            )
                        }
                        else -> viewModel.onPasteContent(text)
                    }
                } catch (exception: SecurityException) {
                    Log.w(TAG, "Clipboard access denied", exception)
                    haptic.failed()
                    Toast
                        .makeText(
                            context,
                            R.string.toast_cannot_access_clipboard,
                            Toast.LENGTH_SHORT,
                        ).show()
                }
            }
        },
        onConfirm = viewModel::onImportConfirmed,
        onCancel = viewModel::reset,
    )
}

internal fun importSuccessMessage(
    resources: Resources,
    event: ImportEvent.ImportSuccess,
): String =
    resources.getQuantityString(
        if (event.techProfileImported) R.plurals.import_success_with_profile else R.plurals.import_success,
        event.templatesImported,
        event.templatesImported,
    )

private class InputTooLargeException(
    maxBytes: Int,
) : IOException("Input exceeds ${formatBytesAsMb(maxBytes.toLong())} limit")

private fun readUtf8TextWithLimit(
    inputStream: java.io.InputStream,
    maxBytes: Int,
): String {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val output = ByteArrayOutputStream(minOf(maxBytes, 1024 * 1024))
    var totalRead = 0

    while (true) {
        val bytesRead = inputStream.read(buffer)
        if (bytesRead == -1) break
        totalRead += bytesRead
        if (totalRead > maxBytes) throw InputTooLargeException(maxBytes)
        output.write(buffer, 0, bytesRead)
    }

    return output.toString(Charsets.UTF_8.name())
}

private fun exceedsImportLimit(
    text: CharSequence,
    maxBytes: Int,
): Boolean =
    text.length > maxBytes ||
        (
            text.length > maxBytes / MAX_UTF8_BYTES_PER_CHAR &&
                text.toString().toByteArray(Charsets.UTF_8).size > maxBytes
        )

private fun showToast(
    context: android.content.Context,
    message: String,
) {
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

private fun showToast(
    context: android.content.Context,
    messageRes: Int,
) {
    Toast.makeText(context, messageRes, Toast.LENGTH_LONG).show()
}

private const val TAG = "ImportRoute"
private const val MAX_UTF8_BYTES_PER_CHAR = 3
