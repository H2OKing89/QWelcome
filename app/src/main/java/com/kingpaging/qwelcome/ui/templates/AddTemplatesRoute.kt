@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.templates

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesViewModel

private enum class Start { WAITING, PICKING_FILE, DONE }

// Android 8 and 9 do not know the ending .json, and apps then name such a file one of the other two.
internal val TEMPLATE_FILE_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream")

/** Reads the clipboard or a file once, after the tap that opened this page and never by itself again. */
@Composable
fun AddTemplatesRoute(
    viewModel: AddTemplatesViewModel,
    fromClipboard: Boolean,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val resolver = LocalContext.current.contentResolver
    val isFocused = LocalWindowInfo.current.isWindowFocused
    var start by rememberSaveable { mutableStateOf(Start.WAITING) }
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            start = Start.DONE
            when {
                uri != null -> viewModel.load { readSharedFile(resolver, uri) }
                !viewModel.hasStarted -> onClose()
            }
        }

    fun read() {
        if (fromClipboard) {
            start = Start.DONE
            // Only its text: for a copied file, Android would open that file here.
            viewModel.load {
                val clip = clipboard.getClipEntry()?.clipData
                clip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.text
                    ?.toString()
                    .orEmpty()
            }
        } else {
            start = Start.PICKING_FILE
            try {
                filePicker.launch(TEMPLATE_FILE_TYPES)
            } catch (_: ActivityNotFoundException) {
                start = Start.DONE
                viewModel.load { null }
            }
        }
    }

    LaunchedEffect(isFocused) {
        when (start) {
            // Android gives the clipboard only to a window in focus, and the menu is just closing.
            Start.WAITING -> if (isFocused || !fromClipboard) read()
            Start.PICKING_FILE -> Unit
            Start.DONE -> if (!viewModel.hasStarted) onClose()
        }
    }

    AddTemplatesScreen(
        uiState = uiState,
        isFile = !fromClipboard,
        onRetry = ::read,
        onChooseReplace = viewModel::chooseReplace,
        onConfirm = viewModel::confirm,
        onClose = onClose,
        results = viewModel.results,
    )
}
