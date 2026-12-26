package com.kingpaging.qwelcome.viewmodel.templates

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.SharedOutcome
import com.kingpaging.qwelcome.data.SharedRead
import com.kingpaging.qwelcome.data.Template
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.IOException

private const val TAG = "AddTemplatesViewModel"

/** The text is longer than any shared templates are, so reading stopped. */
class SharedTextTooBigException : IOException()

sealed interface AddTemplatesUiState {
    data object Reading : AddTemplatesUiState

    enum class Unusable : AddTemplatesUiState { NOT_FOUND, DAMAGED, NEWER, TOO_BIG, UNREADABLE }

    data class Review(
        val read: SharedRead.Templates,
        val outcomes: List<SharedOutcome>,
        val inUseId: String,
        /** The choice was tapped, but [outcomes] do not show it yet. */
        val isPlanning: Boolean = false,
        val isSaving: Boolean = false,
        val saveFailed: Boolean = false,
    ) : AddTemplatesUiState

    data class Added(
        val outcomes: List<SharedOutcome>,
        val inUse: Template,
    ) : AddTemplatesUiState
}

/**
 * Shows templates from a chat or a file and adds them after a tap. Has no SavedStateHandle on purpose: another
 * app could fill it through the request that opens a file. Never logs or keeps a text without a template,
 * because it may be a customer message.
 */
class AddTemplatesViewModel(
    private val repository: ImportExportRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<AddTemplatesUiState>(AddTemplatesUiState.Reading)
    val uiState: StateFlow<AddTemplatesUiState> = _uiState.asStateFlow()

    private val _results = Channel<Boolean>(Channel.BUFFERED)

    /** Whether reading or adding worked, once for every try, also when the page looks the same as before. */
    val results: Flow<Boolean> = _results.receiveAsFlow()

    /** False again after Android closed the app. The page then leaves instead of reading the clipboard unasked. */
    var hasStarted = false
        private set

    private var work: Job? = null
    private var shown: SharedRead.Templates? = null

    /** For each shared ID, the own template as it was shown when Replace was chosen. */
    private var replace = emptyMap<String, Template>()

    /** Templates that were already found, by Import in Settings. */
    fun show(read: SharedRead.Templates) {
        // The same import again after the phone was turned: keep the choices and the result.
        if (read === shown) return
        shown = read
        hasStarted = true
        work?.cancel()
        replace = emptyMap()
        _uiState.value = AddTemplatesUiState.Reading
        work = viewModelScope.launch { _uiState.value = reviewOf(read) }
    }

    @Suppress("TooGenericExceptionCaught") // A file comes from another app, which may throw anything.
    fun load(readText: suspend () -> String?) {
        hasStarted = true
        work?.cancel()
        replace = emptyMap()
        _uiState.value = AddTemplatesUiState.Reading
        work =
            viewModelScope.launch {
                _uiState.value =
                    try {
                        readText()?.let { review(it) } ?: AddTemplatesUiState.Unusable.UNREADABLE
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (_: SharedTextTooBigException) {
                        AddTemplatesUiState.Unusable.TOO_BIG
                    } catch (exception: Exception) {
                        Log.w(TAG, "Could not read shared templates: ${exception.javaClass.simpleName}")
                        AddTemplatesUiState.Unusable.UNREADABLE
                    }
                if (_uiState.value is AddTemplatesUiState.Unusable) _results.send(false)
            }
    }

    private suspend fun review(text: String): AddTemplatesUiState =
        when (val read = repository.readShared(text)) {
            is SharedRead.Templates -> reviewOf(read)
            SharedRead.Unusable.NOT_FOUND -> AddTemplatesUiState.Unusable.NOT_FOUND
            SharedRead.Unusable.DAMAGED -> AddTemplatesUiState.Unusable.DAMAGED
            SharedRead.Unusable.NEWER -> AddTemplatesUiState.Unusable.NEWER
            SharedRead.Unusable.TOO_BIG -> AddTemplatesUiState.Unusable.TOO_BIG
        }

    private suspend fun reviewOf(read: SharedRead.Templates) =
        AddTemplatesUiState.Review(
            read = read,
            outcomes = repository.planShared(read.templates),
            inUseId = repository.templateInUse().id,
        )

    fun chooseReplace(
        outcome: SharedOutcome.Changed,
        isReplacing: Boolean,
    ) {
        val review = _uiState.value as? AddTemplatesUiState.Review ?: return
        if (review.isSaving) return
        val id = outcome.incoming.id
        replace = if (isReplacing) replace + (id to outcome.mine) else replace - id
        _uiState.value = review.copy(isPlanning = true, saveFailed = false)
        work?.cancel()
        work =
            viewModelScope.launch {
                val outcomes = repository.planShared(review.read.templates, replace)
                _uiState.value = review.copy(outcomes = outcomes, isPlanning = false, saveFailed = false)
            }
    }

    /** Does nothing on a second tap, or while the page does not show the last choice yet. */
    fun confirm() {
        val review = _uiState.value as? AddTemplatesUiState.Review ?: return
        if (review.isSaving || review.isPlanning) return
        _uiState.value = review.copy(isSaving = true, saveFailed = false)
        work?.cancel()
        work =
            viewModelScope.launch {
                _uiState.value =
                    try {
                        val outcomes = repository.addShared(review.read.templates, replace)
                        AddTemplatesUiState.Added(outcomes, repository.templateInUse())
                    } catch (exception: IOException) {
                        Log.e(TAG, "Could not store shared templates: ${exception.javaClass.simpleName}")
                        review.copy(isSaving = false, saveFailed = true)
                    }
                _results.send(_uiState.value is AddTemplatesUiState.Added)
            }
    }
}
