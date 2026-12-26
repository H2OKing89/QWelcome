@file:Suppress("FunctionNaming", "PackageNaming")

package com.kingpaging.qwelcome.ui.import_pkg

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.BackupChange
import com.kingpaging.qwelcome.data.BackupTemplate
import com.kingpaging.qwelcome.ui.components.NeonPanel
import com.kingpaging.qwelcome.ui.templates.MessageBox
import com.kingpaging.qwelcome.ui.templates.NameWithStatus
import com.kingpaging.qwelcome.ui.templates.OpenButton

/** One template of a backup. The text of one that replaces another is open, so it is seen before Confirm. */
@Composable
internal fun ImportTemplatePanel(row: BackupTemplate) {
    var isOpen by rememberSaveable { mutableStateOf(row.change == BackupChange.REPLACES) }
    val colors = MaterialTheme.colorScheme
    val (status, background, content) =
        when (row.change) {
            BackupChange.REPLACES ->
                Triple(R.string.import_change_replaces, colors.tertiaryContainer, colors.onTertiaryContainer)
            BackupChange.NEW ->
                Triple(R.string.status_new, colors.secondaryContainer, colors.onSecondaryContainer)
            BackupChange.UNCHANGED ->
                Triple(R.string.import_change_unchanged, colors.surfaceContainerHighest, colors.onSurfaceVariant)
        }
    NeonPanel(modifier = Modifier.fillMaxWidth()) {
        NameWithStatus(row.template.name, stringResource(status), background, content)
        if (row.isInUse) Text(stringResource(R.string.import_in_use_now), color = colors.onSurfaceVariant)
        OpenButton(isOpen, R.string.add_show_text, R.string.add_hide_text) { isOpen = !isOpen }
        if (isOpen) MessageBox(row.template)
    }
}
