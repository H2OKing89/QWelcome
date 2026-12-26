package com.kingpaging.qwelcome.data

import android.util.Log
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.util.ResourceProvider
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val TAG = "ImportValidationService"
private const val MAX_SUPPORTED_SCHEMA_VERSION = EXPORT_SCHEMA_VERSION
private const val TEMPLATE_CONTENT_WARNING_LENGTH = 2000

internal class ImportValidationService(
    private val settingsStore: SettingsStore,
    private val resourceProvider: ResourceProvider,
    private val json: Json,
) {
    suspend fun validateImport(jsonString: String): ImportValidationResult {
        val trimmedJson = jsonString.trim()
        if (trimmedJson.isBlank()) {
            return ImportValidationResult.Invalid(
                resourceProvider.getString(R.string.error_import_empty_input),
            )
        }

        // Size checks protect clipboard/file import paths from oversized payloads.
        val maxSizeLabel = formatBytesAsMb(MAX_IMPORT_SIZE_BYTES.toLong())
        if (trimmedJson.length > MAX_IMPORT_SIZE_BYTES) {
            return ImportValidationResult.Invalid(
                resourceProvider.getString(R.string.error_import_too_large, maxSizeLabel),
            )
        }
        val preciseSize = trimmedJson.toByteArray(Charsets.UTF_8).size
        if (preciseSize > MAX_IMPORT_SIZE_BYTES) {
            return ImportValidationResult.Invalid(
                resourceProvider.getString(R.string.error_import_too_large, maxSizeLabel),
            )
        }

        // Words around the text, such as a sender's name, do no harm.
        val backupJson = trimmedJson.fromFirstToLastBrace()
        val metadata =
            try {
                json.decodeFromString<ExportMetadata>(backupJson)
            } catch (e: SerializationException) {
                Log.i(TAG, "Not an export: ${e.javaClass.simpleName}")
                null
            }
        if (metadata?.kind != ExportKind.FULL_BACKUP) return readSharedTemplates(trimmedJson)

        val warnings = mutableListOf<ImportWarning>()
        if (metadata.schemaVersion > MAX_SUPPORTED_SCHEMA_VERSION) {
            warnings.add(ImportWarning.NewerVersion)
        }
        return parseFullBackup(backupJson, warnings)
    }

    /** Everything but a full backup is somebody's templates, and those have a review page of their own. */
    private fun readSharedTemplates(text: String): ImportValidationResult {
        val reader = SharedTemplateReader(json, resourceProvider.getString(R.string.shared_template_name))
        val messageResId =
            when (val read = reader.read(text)) {
                is SharedRead.Templates -> {
                    if (!read.fromFullBackup) return ImportValidationResult.SharedTemplates(read)
                    R.string.error_import_damaged
                }
                SharedRead.Unusable.NOT_FOUND -> R.string.error_import_nothing_found
                SharedRead.Unusable.DAMAGED -> R.string.error_import_damaged
                SharedRead.Unusable.NEWER -> R.string.error_import_newer
                SharedRead.Unusable.TOO_BIG -> R.string.error_import_too_big
            }
        return ImportValidationResult.Invalid(resourceProvider.getString(messageResId))
    }

    private suspend fun parseFullBackup(
        jsonString: String,
        warnings: MutableList<ImportWarning>,
    ): ImportValidationResult {
        val backup =
            try {
                json.decodeFromString<FullBackup>(jsonString)
            } catch (e: SerializationException) {
                // The exception quotes the file: never log or show it.
                Log.e(TAG, "Failed to parse full backup: ${e.javaClass.simpleName}")
                null
            }
        if (backup == null || TemplateStructureValidation.findError(backup.templates) != null) {
            val isNewer = ImportWarning.NewerVersion in warnings
            val message = if (isNewer) R.string.error_import_newer else R.string.error_import_damaged
            return ImportValidationResult.Invalid(resourceProvider.getString(message))
        }
        warnings.addAll(validateTemplates(backup.templates))

        return ImportValidationResult.ValidFullBackup(
            backup = backup,
            review = review(backup),
            warnings = warnings,
        )
    }

    /** What restoring [backup] would do right now. */
    suspend fun review(backup: FullBackup): BackupReview =
        reviewBackup(
            backup = backup,
            stored = settingsStore.getAllTemplates(),
            inUseId = settingsStore.getActiveTemplateId(),
            myProfile = settingsStore.getTechProfile(),
        )

    private fun validateTemplates(templates: List<Template>): List<ImportWarning> {
        val warnings = mutableListOf<ImportWarning>()

        templates.forEach { template ->
            if (template.content.length > TEMPLATE_CONTENT_WARNING_LENGTH) {
                warnings.add(
                    ImportWarning.LongContent(
                        templateName = template.name,
                        length = template.content.length,
                    ),
                )
            }

            val problems = TemplateProblems.of(template.content)
            if (!problems.isEmpty) {
                warnings.add(
                    ImportWarning.NeedsFixing(
                        templateName = template.name,
                        problems = problems,
                    ),
                )
            }
        }

        return warnings
    }
}
