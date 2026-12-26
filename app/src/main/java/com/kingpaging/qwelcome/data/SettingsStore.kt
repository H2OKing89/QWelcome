package com.kingpaging.qwelcome.data

import android.content.Context
import android.util.Log
import com.kingpaging.qwelcome.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val TAG = "SettingsStore"

/**
 * ID for the built-in default template.
 */
const val DEFAULT_TEMPLATE_ID = "default"

data class TemplateSelectionChange(
    val selectedTemplateId: String,
    val selectedLastUsedAt: Long,
    val previousActiveTemplateId: String,
    val previousSelectedLastUsedAt: Long?,
)

sealed interface TemplateSelectionResult {
    data class Selected(
        val template: Template,
        val change: TemplateSelectionChange,
    ) : TemplateSelectionResult

    data class AlreadyActive(
        val template: Template,
    ) : TemplateSelectionResult

    data class Blocked(
        val template: Template,
        val problems: TemplateProblems,
    ) : TemplateSelectionResult

    data class NotFound(
        val templateId: String,
    ) : TemplateSelectionResult
}

/**
 * Catches [IOException] on a [Flow] of [UserPreferences], logging the error and emitting a default instance.
 * Other exceptions are rethrown. Reduces duplication across DataStore flows.
 */
private fun Flow<UserPreferences>.catchIoException(errorMessage: String): Flow<UserPreferences> =
    catch { exception ->
        if (exception is IOException) {
            Log.e(TAG, errorMessage, exception)
            emit(UserPreferences.getDefaultInstance())
        } else {
            throw exception
        }
    }

private fun mergeTemplates(
    existingTemplates: List<TemplateProto>,
    templates: List<Template>,
): List<TemplateProto> {
    val mergedTemplates = existingTemplates.toMutableList()
    for (template in templates) {
        val existingIndex = mergedTemplates.indexOfFirst { it.id == template.id }
        if (existingIndex >= 0) {
            mergedTemplates[existingIndex] = template.toProto()
        } else {
            mergedTemplates.add(template.toProto())
        }
    }
    return mergedTemplates
}

internal fun Flow<UserPreferences>.readPrivacySettings(): Flow<PrivacySettings> =
    map { preferences ->
        PrivacySettings.fromProto(preferences.privacySettings)
    }.catch { exception ->
        if (exception is IOException) {
            Log.e(TAG, "Error reading privacy settings.", exception)
            emit(
                PrivacySettings(
                    crashReportingEnabled = false,
                    screenCaptureProtectionEnabled = true,
                ),
            )
        } else {
            throw exception
        }
    }

/**
 * Manages app settings and template storage using Proto DataStore.
 */
class SettingsStore(
    private val context: Context,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
) {
    /** The default template that ships with the app */
    private val builtInDefaultTemplate: Template by lazy {
        Template(
            id = DEFAULT_TEMPLATE_ID,
            name = "Default",
            content = context.getString(R.string.welcome_template),
            sortOrder = Int.MIN_VALUE, // Pin built-in default at top
        )
    }

    /** Public accessor for the default template content */
    val defaultTemplateContent: String
        get() = builtInDefaultTemplate.content

    private val dataStore = context.protoDataStore

    // ========== Privacy Settings ==========

    val privacySettingsFlow: Flow<PrivacySettings> = dataStore.data.readPrivacySettings()

    suspend fun savePrivacySettings(settings: PrivacySettings) {
        dataStore.updateData { preferences ->
            preferences
                .toBuilder()
                .setPrivacySettings(settings.toProto())
                .build()
        }
    }

    suspend fun updatePrivacySettings(transform: (PrivacySettings) -> PrivacySettings) {
        dataStore.updateData { preferences ->
            preferences
                .toBuilder()
                .setPrivacySettings(transform(PrivacySettings.fromProto(preferences.privacySettings)).toProto())
                .build()
        }
    }

    // ========== Tech Profile ==========

    val techProfileFlow: Flow<TechProfile> =
        dataStore.data
            .catchIoException("Error reading tech profile.")
            .map { preferences -> TechProfile.fromProto(preferences.techProfile) }

    suspend fun saveTechProfile(profile: TechProfile) {
        dataStore.updateData { preferences ->
            preferences
                .toBuilder()
                .setTechProfile(profile.toProto())
                .build()
        }
    }

    suspend fun getTechProfile(): TechProfile = techProfileFlow.first()

    suspend fun getRestorableSettings(): RestorableSettings =
        dataStore.data
            .catchIoException("Error reading what a backup would change.")
            .first()
            .toRestorableSettings()

    // ========== Templates ==========

    val userTemplatesFlow: Flow<List<Template>> =
        dataStore.data
            .catchIoException("Error reading user templates.")
            .map { prefs -> prefs.templatesList.map { Template.fromProto(it) } }

    val allTemplatesFlow: Flow<List<Template>> =
        userTemplatesFlow.map { userTemplates ->
            listOf(builtInDefaultTemplate) + userTemplates
        }

    val activeTemplateIdFlow: Flow<String> =
        dataStore.data
            .catchIoException("Error reading active template ID.")
            .map { prefs -> prefs.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID } }

    val templateLastUsedFlow: Flow<Map<String, Long>> =
        dataStore.data
            .catchIoException("Error reading template usage history.")
            .map { prefs -> prefs.templateLastUsedEpochMillisMap }

    val activeTemplateFlow: Flow<Template> =
        dataStore.data
            .catchIoException("Error reading active template.")
            .map { prefs ->
                val activeId = prefs.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID }
                if (activeId == DEFAULT_TEMPLATE_ID) {
                    builtInDefaultTemplate
                } else {
                    prefs.templatesList
                        .find { it.id == activeId }
                        ?.let { Template.fromProto(it) }
                        ?: builtInDefaultTemplate
                }
            }

    suspend fun getUserTemplates(): List<Template> = userTemplatesFlow.first()

    suspend fun getAllTemplates(): List<Template> = allTemplatesFlow.first()

    suspend fun getTemplate(id: String): Template? {
        if (id == DEFAULT_TEMPLATE_ID) return builtInDefaultTemplate
        return getUserTemplates().find { it.id == id }
    }

    suspend fun getActiveTemplateId(): String = activeTemplateIdFlow.first()

    suspend fun getActiveTemplate(): Template = activeTemplateFlow.first()

    suspend fun setActiveTemplate(templateId: String): TemplateSelectionResult {
        var selectionResult: TemplateSelectionResult? = null
        dataStore.updateData { preferences ->
            val template = preferences.findTemplate(templateId)
            val problems = template?.let { TemplateProblems.of(it.content) } ?: TemplateProblems()
            selectionResult =
                when {
                    template == null -> TemplateSelectionResult.NotFound(templateId)
                    !problems.isEmpty -> {
                        TemplateSelectionResult.Blocked(
                            template = template,
                            problems = problems,
                        )
                    }
                    preferences.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID } == templateId -> {
                        TemplateSelectionResult.AlreadyActive(template)
                    }
                    else -> {
                        val previousTimestamp = preferences.templateLastUsedEpochMillisMap[templateId]
                        val selectedAt =
                            nextTemplateUseTimestamp(
                                now = currentTimeMillis(),
                                existingTimestamps = preferences.templateLastUsedEpochMillisMap.values,
                            )
                        val change =
                            TemplateSelectionChange(
                                selectedTemplateId = templateId,
                                selectedLastUsedAt = selectedAt,
                                previousActiveTemplateId =
                                    preferences.activeTemplateId.ifEmpty {
                                        DEFAULT_TEMPLATE_ID
                                    },
                                previousSelectedLastUsedAt = previousTimestamp,
                            )
                        TemplateSelectionResult.Selected(template, change)
                    }
                }

            val selected =
                selectionResult as? TemplateSelectionResult.Selected
                    ?: return@updateData preferences
            preferences
                .toBuilder()
                .setActiveTemplateId(selected.template.id)
                .putTemplateLastUsedEpochMillis(
                    selected.template.id,
                    selected.change.selectedLastUsedAt,
                ).build()
        }
        return checkNotNull(selectionResult)
    }

    suspend fun undoTemplateSelection(change: TemplateSelectionChange): Boolean {
        var restoredPreferences: UserPreferences? = null
        val updatedPreferences =
            dataStore.updateData { preferences ->
                restoredPreferences = null
                val activeTemplateId = preferences.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID }
                val selectedLastUsedAt = preferences.templateLastUsedEpochMillisMap[change.selectedTemplateId]
                if (activeTemplateId != change.selectedTemplateId ||
                    selectedLastUsedAt != change.selectedLastUsedAt
                ) {
                    return@updateData preferences
                }

                val restoredActiveTemplateId =
                    preferences.resolveValidTemplateId(
                        change.previousActiveTemplateId,
                    )
                preferences
                    .toBuilder()
                    .setActiveTemplateId(restoredActiveTemplateId)
                    .apply {
                        val previousTimestamp = change.previousSelectedLastUsedAt
                        if (previousTimestamp == null) {
                            removeTemplateLastUsedEpochMillis(change.selectedTemplateId)
                        } else {
                            putTemplateLastUsedEpochMillis(change.selectedTemplateId, previousTimestamp)
                        }
                    }.build()
                    .also { restoredPreferences = it }
            }
        return updatedPreferences == restoredPreferences
    }

    suspend fun restoreActiveTemplate(templateId: String): String {
        var restoredTemplateId = DEFAULT_TEMPLATE_ID
        dataStore.updateData { preferences ->
            restoredTemplateId = preferences.resolveValidTemplateId(templateId)
            preferences
                .toBuilder()
                .setActiveTemplateId(restoredTemplateId)
                .build()
        }
        return restoredTemplateId
    }

    suspend fun saveTemplate(template: Template) {
        TemplateStructureValidation.requireValidUserTemplates(listOf(template))
        dataStore.updateData { prefs ->
            val newTemplates = prefs.templatesList.filterNot { it.id == template.id } + template.toProto()
            prefs
                .toBuilder()
                .clearTemplates()
                .addAllTemplates(newTemplates)
                .build()
        }
    }

    suspend fun saveTemplates(templates: List<Template>) {
        TemplateStructureValidation.requireValidUserTemplates(templates)
        val validTemplates = templates
        if (validTemplates.isEmpty()) return

        dataStore.updateData { prefs ->
            prefs
                .toBuilder()
                .clearTemplates()
                .addAllTemplates(mergeTemplates(prefs.templatesList, validTemplates))
                .build()
        }
    }

    /**
     * Adds templates that somebody shared, already cleaned, in one transaction. Only templates change: the
     * message in use, the profile and every template that is not in [replace] stay as they are.
     */
    internal suspend fun addSharedTemplates(
        incoming: List<Template>,
        replace: Map<String, Template>,
    ): List<SharedOutcome> {
        var outcomes = emptyList<SharedOutcome>()
        dataStore.updateData { preferences ->
            val mine = listOf(builtInDefaultTemplate) + preferences.templatesList.map { Template.fromProto(it) }
            val inUseId = preferences.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID }
            outcomes = planSharedTemplates(incoming, mine, inUseId, replace)
            val toStore = outcomes.mapNotNull { it.toStore }
            TemplateStructureValidation.requireValidUserTemplates(toStore)
            if (toStore.isEmpty()) return@updateData preferences
            preferences
                .toBuilder()
                .clearTemplates()
                .addAllTemplates(mergeTemplates(preferences.templatesList, toStore))
                .build()
        }
        return outcomes
    }

    /**
     * Applies all selected full-backup values in one DataStore transaction.
     * A null profile or active template ID leaves the corresponding stored value unchanged.
     *
     * @param isAsReviewed gets what is stored at this moment. When it says that this is no longer what the
     * review page was about, nothing is written and the result is false.
     */
    suspend fun restoreFullBackup(
        templates: List<Template>,
        techProfile: TechProfile?,
        activeTemplateId: String?,
        isAsReviewed: (RestorableSettings) -> Boolean = { true },
    ): Boolean {
        TemplateStructureValidation.requireValidUserTemplates(templates)
        val validTemplates = templates
        var isRestored = true
        dataStore.updateData { preferences ->
            isRestored = isAsReviewed(preferences.toRestorableSettings())
            if (!isRestored) return@updateData preferences

            val builder = preferences.toBuilder()

            if (validTemplates.isNotEmpty()) {
                builder.clearTemplates().addAllTemplates(
                    mergeTemplates(preferences.templatesList, validTemplates),
                )
            }

            if (techProfile != null) {
                builder.techProfile = techProfile.toProto()
            }

            if (activeTemplateId != null) {
                val updatedPreferences = builder.build()
                val requestedTemplateExists =
                    activeTemplateId == DEFAULT_TEMPLATE_ID ||
                        updatedPreferences.templatesList.any { it.id == activeTemplateId }
                if (requestedTemplateExists) {
                    builder.activeTemplateId = updatedPreferences.resolveValidTemplateId(activeTemplateId)
                }
            }

            builder.build()
        }
        return isRestored
    }

    suspend fun deleteTemplate(templateId: String) {
        require(templateId != DEFAULT_TEMPLATE_ID) { "Cannot delete the default template" }
        dataStore.updateData { prefs ->
            val builder = prefs.toBuilder()
            val newTemplates = prefs.templatesList.filterNot { it.id == templateId }
            builder.clearTemplates().addAllTemplates(newTemplates)
            builder.removeTemplateLastUsedEpochMillis(templateId)
            if (builder.activeTemplateId == templateId) {
                builder.activeTemplateId = DEFAULT_TEMPLATE_ID
            }
            builder.build()
        }
    }

    /** Up to 2.9.0 the app kept a list of the apps used for sharing. Reserve field 6 in the version after 2.10.0. */
    suspend fun forgetRecentShareApps() {
        dataStore.updateData { prefs ->
            if (prefs.recentSharePackagesCount == 0) prefs else prefs.toBuilder().clearRecentSharePackages().build()
        }
    }

    suspend fun resetToDefaultTemplate() {
        dataStore.updateData { prefs ->
            prefs
                .toBuilder()
                .clearTemplates()
                .clearTemplateLastUsedEpochMillis()
                .setActiveTemplateId(DEFAULT_TEMPLATE_ID)
                .build()
        }
    }

    private fun UserPreferences.toRestorableSettings() =
        RestorableSettings(
            templates = listOf(builtInDefaultTemplate) + templatesList.map { Template.fromProto(it) },
            inUseId = activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID },
            profile = TechProfile.fromProto(techProfile),
        )

    private fun UserPreferences.findTemplate(templateId: String): Template? =
        when (templateId) {
            DEFAULT_TEMPLATE_ID -> builtInDefaultTemplate
            else -> templatesList.firstOrNull { it.id == templateId }?.let { Template.fromProto(it) }
        }

    /** For Undo and backups. Broken details do not count here: sending checks them, and the message in use stays. */
    private fun UserPreferences.resolveValidTemplateId(templateId: String): String =
        findTemplate(templateId)
            ?.takeIf { it.canBeRestoredAsInUse() }
            ?.id
            ?: DEFAULT_TEMPLATE_ID
}

/** The review page of an import uses it too, so it names the message that is really in use afterwards. */
internal fun Template.canBeRestoredAsInUse(): Boolean = Template.hasRequiredPlaceholders(content)

internal fun nextTemplateUseTimestamp(
    now: Long,
    existingTimestamps: Collection<Long>,
): Long {
    val latestTimestamp = existingTimestamps.maxOrNull() ?: 0L
    return if (latestTimestamp == Long.MAX_VALUE) {
        Long.MAX_VALUE
    } else {
        maxOf(now, latestTimestamp + 1L)
    }
}
