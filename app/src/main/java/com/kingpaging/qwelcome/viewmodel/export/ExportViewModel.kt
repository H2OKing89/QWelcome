package com.kingpaging.qwelcome.viewmodel.export

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.data.ExportResult
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.SharedFiles
import com.kingpaging.qwelcome.data.backupFileName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

enum class ExportType {
    FULL_BACKUP,
}

data class ExportUiState(
    val isExporting: Boolean = false,
    val currentlyExportingType: ExportType? = null,
    val lastExportedJson: String? = null,
    val lastExportType: ExportType? = null,
    val templateCount: Int = 0,
)

private data class PendingFileExport(
    val content: String,
    val type: ExportType,
)

sealed class ExportEvent {
    data class ExportSuccess(
        val type: ExportType,
    ) : ExportEvent()

    /** Without a message when nothing more is known. */
    data class ExportError(
        val message: String? = null,
    ) : ExportEvent()

    data class ShareReady(
        val uri: Uri,
        val fileName: String,
        val type: ExportType,
    ) : ExportEvent()

    data class RequestFileSave(
        val suggestedName: String,
    ) : ExportEvent()

    data class FileSaved(
        val type: ExportType,
    ) : ExportEvent()

    object FileSaveFailed : ExportEvent()
}

class ExportViewModel(
    private val repository: ImportExportRepository,
    private val sharedFiles: SharedFiles,
    private val contentResolver: ContentResolver,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ExportEvent>(replay = 1)
    val events: SharedFlow<ExportEvent> = _events.asSharedFlow()

    private val pendingFileExport = MutableStateFlow<PendingFileExport?>(null)

    companion object {
        private const val TAG = "ExportViewModel"
    }

    fun exportFullBackup() {
        if (_uiState.value.isExporting) return
        export(ExportType.FULL_BACKUP) {
            repository.exportFullBackup()
        }
    }

    private fun export(
        type: ExportType,
        action: suspend () -> ExportResult,
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExporting = true,
                    currentlyExportingType = type,
                    lastExportedJson = null, // Clear previous result
                    lastExportType = null,
                )
            }
            try {
                when (val result = action()) {
                    is ExportResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isExporting = false,
                                currentlyExportingType = null,
                                lastExportedJson = result.json,
                                lastExportType = type,
                                templateCount = result.templateCount,
                            )
                        }
                        _events.emit(ExportEvent.ExportSuccess(type))
                    }
                    is ExportResult.Error -> {
                        _uiState.update { it.copy(isExporting = false, currentlyExportingType = null) }
                        _events.emit(ExportEvent.ExportError(result.message))
                    }
                }
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isExporting = false, currentlyExportingType = null) }
                Log.e(TAG, "Export failed", e)
                _events.emit(ExportEvent.ExportError())
            }
        }
    }

    fun onShareRequested() =
        viewModelScope.launch {
            val currentState = _uiState.value
            if (currentState.lastExportedJson != null && currentState.lastExportType != null) {
                val fileName = backupFileName()
                try {
                    val uri = sharedFiles.write(fileName, currentState.lastExportedJson)
                    _events.emit(ExportEvent.ShareReady(uri, fileName, currentState.lastExportType))
                } catch (e: IOException) {
                    Log.w(TAG, "Could not write the file to share", e)
                    _events.emit(ExportEvent.ExportError())
                }
            }
        }

    fun onSaveToFileRequested() =
        viewModelScope.launch {
            val currentState = _uiState.value
            if (currentState.lastExportedJson != null && currentState.lastExportType != null) {
                val pendingExport =
                    PendingFileExport(
                        content = currentState.lastExportedJson,
                        type = currentState.lastExportType,
                    )
                // A second tap while the file picker opens changes nothing.
                if (!pendingFileExport.compareAndSet(expect = null, update = pendingExport)) return@launch
                _events.emit(ExportEvent.RequestFileSave(backupFileName()))
            }
        }

    fun savePendingFileExport(uri: Uri) {
        viewModelScope.launch {
            writePendingFileExport(uri)
        }
    }

    private suspend fun writePendingFileExport(uri: Uri) {
        val pendingExport =
            pendingFileExport.getAndUpdate { null } ?: run {
                _events.emit(ExportEvent.FileSaveFailed)
                return
            }

        try {
            withContext(Dispatchers.IO) {
                // "t" empties a file that is replaced. With "w" alone, the end of a longer old backup can
                // stay behind the new one, and Import refuses the file.
                val outputStream =
                    contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Could not open output stream")
                outputStream.use { it.write(pendingExport.content.toByteArray(Charsets.UTF_8)) }
            }
            _events.emit(ExportEvent.FileSaved(pendingExport.type))
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            // The chosen storage app can answer with any kind of error, for example to a mode it does not know.
            Log.w(TAG, "Could not save the export to the chosen file", e)
            _events.emit(ExportEvent.FileSaveFailed)
        }
    }

    fun onFileSaveCancelled() {
        pendingFileExport.value = null
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun clearReplayedEvent() {
        _events.resetReplayCache()
    }
}
