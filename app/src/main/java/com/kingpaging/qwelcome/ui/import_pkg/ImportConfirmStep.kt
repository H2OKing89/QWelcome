@file:Suppress("FunctionNaming", "PackageNaming")

package com.kingpaging.qwelcome.ui.import_pkg

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.BackupChange
import com.kingpaging.qwelcome.data.ImportValidationResult
import com.kingpaging.qwelcome.data.ImportWarning
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.profileToRestore
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle
import com.kingpaging.qwelcome.ui.components.NeonPanel
import com.kingpaging.qwelcome.util.AndroidResourceProvider

@Composable
internal fun ImportConfirmStep(
    isLoading: Boolean,
    validationResult: ImportValidationResult,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.title_ready_to_import), style = MaterialTheme.typography.titleLarge)
        NeonPanel { ImportValidationDetails(validationResult) }
        if (validationResult is ImportValidationResult.ValidFullBackup) {
            validationResult.review.templates.forEach { key(it.template.id) { ImportTemplatePanel(it) } }
        }
        ImportConfirmationActions(isLoading, onConfirm, onCancel)
    }
}

@Composable
private fun ImportValidationDetails(validationResult: ImportValidationResult) {
    when (validationResult) {
        is ImportValidationResult.ValidFullBackup -> ImportFullBackupDetails(validationResult)
        is ImportValidationResult.SharedTemplates,
        is ImportValidationResult.Invalid,
        ->
            Text(
                stringResource(R.string.error_invalid_import_data),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
    }
}

@Composable
private fun ImportReviewText(
    @StringRes textRes: Int,
) {
    Text(
        stringResource(textRes),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
}

@Composable
private fun ImportFullBackupDetails(result: ImportValidationResult.ValidFullBackup) {
    ImportReviewText(R.string.text_import_review_full_backup)
    InfoRow(
        stringResource(R.string.label_tech_profile),
        when (result.review.profile) {
            null -> stringResource(R.string.import_profile_missing)
            BackupChange.UNCHANGED -> stringResource(R.string.import_profile_unchanged)
            else ->
                stringResource(
                    R.string.import_profile_becomes,
                    result.backup
                        .profileToRestore()
                        ?.describe()
                        .orEmpty(),
                )
        },
    )
    InfoRow(stringResource(R.string.import_in_use_afterwards), result.review.nameInUseAfterwards)
    ImportWarnings(result.warnings)
}

@Composable
private fun ImportWarnings(warnings: List<ImportWarning>) {
    if (warnings.isEmpty()) return

    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    Text(
        text = stringResource(R.string.import_warnings_title),
        style = MaterialTheme.typography.titleSmall,
    )
    warnings.forEach { warning ->
        val message =
            when (warning) {
                ImportWarning.NewerVersion -> stringResource(R.string.import_warning_newer_version)
                is ImportWarning.LongContent ->
                    stringResource(R.string.import_warning_long_content, warning.templateName, warning.length)
                is ImportWarning.NeedsFixing ->
                    stringResource(
                        R.string.import_warning_needs_fixing,
                        warning.templateName,
                        warning.problems.describe(AndroidResourceProvider(LocalContext.current)),
                    )
            }
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private fun TechProfile.describe(): String = listOf(name, title, dept).filter { it.isNotBlank() }.joinToString(", ")

@Composable
private fun ImportConfirmationActions(
    isLoading: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    if (isLoading) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
        Text(
            stringResource(R.string.status_importing),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    } else {
        ImportConfirmationButtons(onConfirm, onCancel)
    }
}

@Composable
private fun ImportConfirmationButtons(
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        NeonButton(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                Icons.Default.Check,
                contentDescription = stringResource(R.string.content_desc_confirm_import),
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_confirm))
        }
        NeonButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
            style = NeonButtonStyle.TERTIARY,
        ) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
