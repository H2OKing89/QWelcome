@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.export

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle
import com.kingpaging.qwelcome.ui.theme.LocalCyberColors
import com.kingpaging.qwelcome.viewmodel.export.ExportType

@Composable
internal fun ExportResultSection(
    isReady: Boolean,
    exportType: ExportType?,
    templateCount: Int,
    onShareRequested: () -> Unit,
    onSaveToFileRequested: () -> Unit,
) {
    AnimatedVisibility(
        visible = isReady,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        ExportResultContent(
            exportType = exportType,
            templateCount = templateCount,
            onShareRequested = onShareRequested,
            onSaveToFileRequested = onSaveToFileRequested,
        )
    }
}

@Composable
private fun ExportResultContent(
    exportType: ExportType?,
    templateCount: Int,
    onShareRequested: () -> Unit,
    onSaveToFileRequested: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        ExportResultHeader(exportType, templateCount)
        ExportSaveToFileAction(onSaveToFileRequested)
        ExportShareAction(onShareRequested)
    }
}

@Composable
private fun ExportResultHeader(
    exportType: ExportType?,
    templateCount: Int,
) {
    val typeName =
        when (exportType) {
            ExportType.FULL_BACKUP -> stringResource(R.string.export_type_full_backup)
            null -> ""
        }
    val templateCountText =
        pluralStringResource(
            R.plurals.template_count,
            templateCount,
            templateCount,
        )
    Text(
        stringResource(R.string.status_export_ready, typeName, templateCountText),
        style = MaterialTheme.typography.titleMedium,
        color = LocalCyberColors.current.success,
    )
}

@Composable
private fun ExportShareAction(onShareRequested: () -> Unit) {
    NeonButton(
        onClick = onShareRequested,
        style = NeonButtonStyle.SECONDARY,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            Icons.Default.Share,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.action_share))
    }
}

@Composable
private fun ExportSaveToFileAction(onSaveToFileRequested: () -> Unit) {
    NeonButton(
        onClick = onSaveToFileRequested,
        style = NeonButtonStyle.PRIMARY,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            Icons.Default.SaveAlt,
            contentDescription = stringResource(R.string.content_desc_save_to_file),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.action_save_to_file))
    }
}
