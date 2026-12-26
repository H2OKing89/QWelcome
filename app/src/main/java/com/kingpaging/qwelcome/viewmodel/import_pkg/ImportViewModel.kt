package com.kingpaging.qwelcome.viewmodel.import_pkg

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.ImportApplyResult
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.ImportValidationResult
import com.kingpaging.qwelcome.data.SharedRead
import com.kingpaging.qwelcome.util.ResourceProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ImportViewModel"

sealed class ImportStep {
    object Idle : ImportStep()

    data class Validated(
        val validationResult: ImportValidationResult,
    ) : ImportStep()

    /** Templates without a backup around them. */
    data class Shared(
        val read: SharedRead.Templates,
    ) : ImportStep()

    data class Complete(
        val profileImported: Boolean,
    ) : ImportStep()
}

data class ImportUiState(
    val isImporting: Boolean = false,
    val step: ImportStep = ImportStep.Idle,
    val error: String? = null,
)

sealed class ImportEvent {
    data class ImportSuccess(
        val templatesImported: Int,
        val techProfileImported: Boolean,
    ) : ImportEvent()

    data class ImportFailed(
        val message: String,
    ) : ImportEvent()

    /** The file or text cannot be used. The page itself says why. */
    object ImportRejected : ImportEvent()

    object RequestFileOpen : ImportEvent()
}

class ImportViewModel(
    private val repository: ImportExportRepository,
    private val resourceProvider: ResourceProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ImportEvent>(replay = 1)
    val events: SharedFlow<ImportEvent> = _events.asSharedFlow()

    // Track in-flight import jobs for cancellation on reset
    private var importJob: Job? = null

    init {
        reset()
    }

    fun onOpenFileRequest() =
        viewModelScope.launch {
            _events.emit(ImportEvent.RequestFileOpen)
        }

    fun onJsonContentReceived(json: String) {
        if (_uiState.value.isImporting) return
        _uiState.update { it.copy(isImporting = true, error = null) }

        importJob?.cancel()
        importJob =
            viewModelScope.launch {
                try {
                    when (val result = repository.validateImport(json)) {
                        is ImportValidationResult.SharedTemplates ->
                            _uiState.update { it.copy(isImporting = false, step = ImportStep.Shared(result.read)) }
                        is ImportValidationResult.ValidFullBackup -> {
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    step = ImportStep.Validated(result),
                                )
                            }
                        }
                        is ImportValidationResult.Invalid -> {
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    error = result.message,
                                    step = ImportStep.Idle,
                                )
                            }
                            _events.emit(ImportEvent.ImportRejected)
                        }
                    }
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Import failed: ${e.javaClass.simpleName}")
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            error = resourceProvider.getString(R.string.error_import_failed),
                            step = ImportStep.Idle,
                        )
                    }
                    _events.emit(ImportEvent.ImportRejected)
                }
            }
    }

    fun onImportConfirmed() {
        val currentStep = _uiState.value.step
        if (currentStep !is ImportStep.Validated || _uiState.value.isImporting) return

        _uiState.update { it.copy(isImporting = true, error = null) }
        importJob?.cancel()
        importJob =
            viewModelScope.launch {
                try {
                    // Apply the import based on the validation result type
                    val applyResult =
                        when (val validationResult = currentStep.validationResult) {
                            is ImportValidationResult.ValidFullBackup -> {
                                repository.applyFullBackup(
                                    backup = validationResult.backup,
                                    importTechProfile = true,
                                    importDefaultTemplate = true,
                                    review = validationResult.review,
                                )
                            }
                            is ImportValidationResult.SharedTemplates,
                            is ImportValidationResult.Invalid,
                            -> {
                                // This shouldn't happen as we check before calling this function
                                _uiState.update { it.copy(isImporting = false) }
                                return@launch
                            }
                        }

                    when (applyResult) {
                        ImportApplyResult.ChangedMeanwhile -> showChangedReview(currentStep.validationResult)
                        is ImportApplyResult.Success -> {
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    step = ImportStep.Complete(profileImported = applyResult.techProfileImported),
                                )
                            }
                            _events.emit(
                                ImportEvent.ImportSuccess(
                                    templatesImported = applyResult.templatesImported,
                                    techProfileImported = applyResult.techProfileImported,
                                ),
                            )
                        }
                        is ImportApplyResult.Error -> {
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    error = applyResult.message,
                                    step = ImportStep.Idle, // Reset on failure
                                )
                            }
                            _events.emit(ImportEvent.ImportFailed(applyResult.message))
                        }
                    }
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Import failed: ${e.javaClass.simpleName}")
                    val errorMessage = resourceProvider.getString(R.string.error_import_failed)
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            error = errorMessage,
                            step = ImportStep.Idle, // Reset on failure
                        )
                    }
                    _events.emit(ImportEvent.ImportFailed(errorMessage))
                }
            }
    }

    /** A template was changed in another window meanwhile, so what was confirmed is not what would happen. */
    private suspend fun showChangedReview(shown: ImportValidationResult) {
        if (shown !is ImportValidationResult.ValidFullBackup) return
        val result = shown.copy(review = repository.reviewBackup(shown.backup))
        _uiState.update { it.copy(isImporting = false, step = ImportStep.Validated(result)) }
        _events.emit(ImportEvent.ImportFailed(resourceProvider.getString(R.string.import_changed_meanwhile)))
    }

    fun onPasteContent(json: String) {
        onJsonContentReceived(json)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun clearReplayedEvent() {
        _events.resetReplayCache()
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun reset() {
        // Cancel any in-flight import operations
        importJob?.cancel()
        importJob = null
        _uiState.value = ImportUiState()
        clearReplayedEvent()
    }
}
