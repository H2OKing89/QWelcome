package com.kingpaging.qwelcome.data

import android.util.Log
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.util.ResourceProvider
import kotlinx.serialization.SerializationException
import java.io.IOException

private const val TAG = "ImportApplyService"

@Suppress("TooGenericExceptionCaught")
internal class ImportApplyService(
    private val settingsStore: SettingsStore,
    private val resourceProvider: ResourceProvider,
) {
    suspend fun applyFullBackup(
        backup: FullBackup,
        importTechProfile: Boolean = false,
        importDefaultTemplate: Boolean = true,
        review: BackupReview? = null,
    ): ImportApplyResult {
        return try {
            TemplateStructureValidation.findError(backup.templates)?.let { error ->
                return ImportApplyResult.Error(resourceProvider.getString(error.messageResId))
            }
            val techProfile = if (importTechProfile) backup.profileToRestore() else null
            val activeTemplateId =
                if (importDefaultTemplate) {
                    backup.defaults.defaultTemplateId ?: DEFAULT_TEMPLATE_ID
                } else {
                    null
                }

            val isRestored =
                settingsStore.restoreFullBackup(
                    templates = backup.templates,
                    techProfile = techProfile,
                    activeTemplateId = activeTemplateId,
                    isAsReviewed = { stored -> review == null || reviewBackup(backup, stored) == review },
                )
            if (isRestored) {
                ImportApplyResult.Success(
                    templatesImported = backup.templates.size,
                    techProfileImported = techProfile != null,
                )
            } else {
                ImportApplyResult.ChangedMeanwhile
            }
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.e(TAG, "I/O failure while applying full backup", e)
            ImportApplyResult.Error(resourceProvider.getString(R.string.error_import_failed))
        } catch (e: SerializationException) {
            Log.e(TAG, "Serialization failure while applying full backup", e)
            ImportApplyResult.Error(resourceProvider.getString(R.string.error_import_failed))
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Invalid import data while applying full backup", e)
            ImportApplyResult.Error(resourceProvider.getString(R.string.error_import_failed))
        } catch (e: Exception) {
            // Fallback for unexpected runtime failures from persistence/runtime layers.
            Log.e(TAG, "Failed to apply full backup", e)
            ImportApplyResult.Error(resourceProvider.getString(R.string.error_import_failed))
        }
    }
}
