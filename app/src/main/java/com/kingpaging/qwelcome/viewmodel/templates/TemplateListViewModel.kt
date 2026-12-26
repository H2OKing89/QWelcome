package com.kingpaging.qwelcome.viewmodel.templates

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.MAX_SHARED_CONTENT_LENGTH
import com.kingpaging.qwelcome.data.MAX_SHARED_LENGTH
import com.kingpaging.qwelcome.data.MAX_SHARED_TEMPLATES
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.SharedFiles
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.data.TemplateSelectionChange
import com.kingpaging.qwelcome.data.TemplateSelectionResult
import com.kingpaging.qwelcome.data.TemplateText
import com.kingpaging.qwelcome.data.freeTemplateName
import com.kingpaging.qwelcome.data.templateFileName
import com.kingpaging.qwelcome.util.ResourceProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "TemplateListViewModel"

internal fun filterAndOrderTemplates(
    templates: List<Template>,
    activeTemplateId: String,
    searchQuery: String,
    templateLastUsedAt: Map<String, Long> = emptyMap(),
): List<Template> {
    val query = searchQuery.trim()
    val matchingTemplates =
        templates.filter { template ->
            query.isEmpty() ||
                template.name.contains(query, ignoreCase = true) ||
                template.content.contains(query, ignoreCase = true)
        }
    return matchingTemplates
        .withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<Template>> { it.value.id == activeTemplateId }
                .thenByDescending { templateLastUsedAt[it.value.id] ?: Long.MIN_VALUE }
                .thenBy { it.index },
        ).map { it.value }
}

/**
 * UI state for the template list screen.
 */
data class TemplateListUiState(
    val templates: List<Template> = emptyList(),
    val activeTemplateId: String = DEFAULT_TEMPLATE_ID,
    val isLoading: Boolean = true,
    val showDeleteConfirmation: Template? = null,
    val searchQuery: String = "",
    val templateLastUsedAt: Map<String, Long> = emptyMap(),
)

/**
 * One-shot events for the template list screen.
 */
sealed class TemplateListEvent {
    data class Error(
        val message: String,
    ) : TemplateListEvent()

    data class TemplateDeleted(
        val name: String,
    ) : TemplateListEvent()

    data class TemplateDuplicated(
        val template: Template,
    ) : TemplateListEvent()

    /** The editor has just closed. A template that is not in use yet can be put to use from here. */
    data class TemplateSaved(
        val template: Template,
        val isNew: Boolean,
        val canBeUsed: Boolean,
    ) : TemplateListEvent()

    data class ActiveTemplateChanged(
        val template: Template,
        val change: TemplateSelectionChange,
    ) : TemplateListEvent()

    data class TemplateSelectionBlocked(
        val template: Template,
        val problems: TemplateProblems,
    ) : TemplateListEvent()

    /** One template as readable text, for any chat. */
    data class TextReady(
        val text: String,
    ) : TemplateListEvent()

    data class FileReady(
        val uri: Uri,
        val fileName: String,
        val subject: String,
    ) : TemplateListEvent()

    data class ShareBlocked(
        val template: Template,
        val problems: TemplateProblems,
    ) : TemplateListEvent()
}

/**
 * ViewModel for the template list/management screen.
 * Handles CRUD operations for templates.
 */
class TemplateListViewModel(
    private val settingsStore: SettingsStore,
    private val resourceProvider: ResourceProvider,
    private val repository: ImportExportRepository,
    private val sharedFiles: SharedFiles,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TemplateListUiState())
    val uiState: StateFlow<TemplateListUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<TemplateListEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<TemplateListEvent> = _events.asSharedFlow()

    init {
        // Combine templates and active template ID into UI state
        viewModelScope.launch {
            combine(
                settingsStore.allTemplatesFlow,
                settingsStore.activeTemplateIdFlow,
                settingsStore.templateLastUsedFlow,
            ) { templates, activeId, templateLastUsedAt ->
                TemplateListUiState(
                    templates = templates,
                    activeTemplateId = activeId,
                    templateLastUsedAt = templateLastUsedAt,
                    isLoading = false,
                )
            }.collect { newState ->
                _uiState.update { current ->
                    current.copy(
                        templates = newState.templates,
                        activeTemplateId = newState.activeTemplateId,
                        templateLastUsedAt = newState.templateLastUsedAt,
                        isLoading = newState.isLoading,
                    )
                }
            }
        }
    }

    /**
     * Set the active template.
     */
    fun setActiveTemplate(templateId: String) {
        viewModelScope.launch {
            try {
                when (val result = settingsStore.setActiveTemplate(templateId)) {
                    is TemplateSelectionResult.Selected -> {
                        emitEvent(
                            TemplateListEvent.ActiveTemplateChanged(result.template, result.change),
                        )
                    }
                    is TemplateSelectionResult.Blocked -> {
                        emitEvent(
                            TemplateListEvent.TemplateSelectionBlocked(
                                result.template,
                                result.problems,
                            ),
                        )
                    }
                    is TemplateSelectionResult.NotFound -> {
                        emitError(R.string.error_template_not_found)
                    }
                    is TemplateSelectionResult.AlreadyActive -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to set active template", e)
                emitError(R.string.error_template_select_failed)
            }
        }
    }

    fun undoTemplateSelection(change: TemplateSelectionChange) {
        viewModelScope.launch {
            try {
                settingsStore.undoTemplateSelection(change)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to undo template selection", e)
                emitError(R.string.error_template_undo_failed)
            }
        }
    }

    /**
     * Show delete confirmation dialog for a template.
     */
    fun showDeleteConfirmation(template: Template) {
        _uiState.update { it.copy(showDeleteConfirmation = template) }
    }

    /**
     * Dismiss delete confirmation dialog.
     */
    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = null) }
    }

    /**
     * Delete a template after confirmation.
     * If deleting the currently active template, resets to DEFAULT_TEMPLATE_ID.
     */
    fun deleteTemplate(templateId: String) {
        viewModelScope.launch {
            try {
                val template = settingsStore.getTemplate(templateId)
                val name = template?.name ?: resourceProvider.getString(R.string.label_template)

                settingsStore.deleteTemplate(templateId)
                _uiState.update { it.copy(showDeleteConfirmation = null) }
                emitEvent(TemplateListEvent.TemplateDeleted(name))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete template", e)
                emitError(R.string.error_template_delete_failed)
            }
        }
    }

    /**
     * Duplicate a template.
     */
    fun duplicateTemplate(template: Template) {
        viewModelScope.launch {
            try {
                val duplicate = copyWithFreeName(template)
                settingsStore.saveTemplate(duplicate)
                emitEvent(
                    TemplateListEvent.TemplateDuplicated(duplicate),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to duplicate template", e)
                emitError(R.string.error_template_duplicate_failed)
            }
        }
    }

    private suspend fun copyWithFreeName(template: Template): Template {
        val takenNames =
            (settingsStore.getAllTemplates() + template).mapTo(
                mutableSetOf(),
            ) { TemplateText.nameKey(it.name) }
        val name = freeTemplateName(template.name, takenNames) { if (it == 2) " (Copy)" else " (Copy ${it - 1})" }
        return template.duplicate(name)
    }

    fun shareAsText(templateId: String) =
        share(listOf(templateId)) { templates ->
            TemplateListEvent.TextReady(TemplateText.write(templates.single()))
        }

    fun shareAsFile(templateIds: List<String>) =
        share(templateIds) { templates ->
            val file = repository.exportTemplatePack(templates)
            if (file.toByteArray().size > MAX_SHARED_LENGTH) return@share TemplateListEvent.Error(tooBigToShare())
            val names = templates.map { it.name }
            val fileName = templateFileName(names)
            TemplateListEvent.FileReady(
                uri = sharedFiles.write(fileName, file),
                fileName = fileName,
                subject =
                    names.singleOrNull()?.let { resourceProvider.getString(R.string.share_subject_one, it) }
                        ?: resourceProvider.getString(R.string.share_subject_many, names.size),
            )
        }

    private fun tooBigToShare() = resourceProvider.getString(R.string.share_too_big)

    /** A colleague should never get a template that does not work, so one that needs fixing stays here. */
    private fun share(
        templateIds: List<String>,
        prepare: suspend (List<Template>) -> TemplateListEvent,
    ) {
        viewModelScope.launch {
            try {
                val templates = settingsStore.getUserTemplates().filter { it.id in templateIds }
                if (templates.isEmpty()) return@launch emitError(R.string.error_template_not_found)
                // Hello on the other phone refuses more than this, so it must not leave.
                val isTooBig =
                    templates.size > MAX_SHARED_TEMPLATES ||
                        templates.any { it.content.length > MAX_SHARED_CONTENT_LENGTH }
                val broken = templates.firstOrNull { !TemplateProblems.of(it.content).isEmpty }
                emitEvent(
                    when {
                        isTooBig -> TemplateListEvent.Error(tooBigToShare())
                        broken != null -> TemplateListEvent.ShareBlocked(broken, TemplateProblems.of(broken.content))
                        else -> prepare(templates)
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to share templates: ${e.javaClass.simpleName}")
                emitError(R.string.share_failed)
            }
        }
    }

    /**
     * Update the search query for filtering templates.
     */
    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    private suspend fun emitEvent(event: TemplateListEvent) = _events.emit(event)

    private suspend fun emitError(messageResId: Int) =
        emitEvent(TemplateListEvent.Error(resourceProvider.getString(messageResId)))
}
