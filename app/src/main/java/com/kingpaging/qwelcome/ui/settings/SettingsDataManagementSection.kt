@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kingpaging.qwelcome.R

@Composable
internal fun SettingsDataManagementSection(
    onOpenExport: () -> Unit,
    onOpenImport: () -> Unit,
) {
    Text(
        text = stringResource(R.string.settings_backup_intro),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SettingsActionRow(
        title = stringResource(R.string.settings_backup_export_title),
        description = stringResource(R.string.settings_backup_export_summary),
        icon = Icons.Default.SettingsBackupRestore,
        onClick = onOpenExport,
    )
    SettingsActionRow(
        title = stringResource(R.string.settings_backup_import_title),
        description = stringResource(R.string.settings_backup_import_summary),
        icon = Icons.Default.FileOpen,
        onClick = onOpenImport,
    )
}
