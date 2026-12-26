@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.data.PLACEHOLDER_LABELS
import com.kingpaging.qwelcome.ui.theme.LocalDarkTheme

@Composable
fun InteractivePlaceholderChip(
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRequired: Boolean = false,
) {
    val isDark = LocalDarkTheme.current
    val colorScheme = MaterialTheme.colorScheme
    val chipColor = colorScheme.primary
    val containerAlpha =
        if (isRequired) {
            if (isDark) 0.22f else 0.16f
        } else {
            if (isDark) 0.12f else 0.08f
        }
    val borderAlpha = if (isRequired) 0.7f else 0.3f
    val borderWidth = 1.dp
    val textAlpha = 1f

    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        shape = MaterialTheme.shapes.small,
        color = chipColor.copy(alpha = containerAlpha),
        border =
            BorderStroke(
                width = borderWidth,
                color = chipColor.copy(alpha = borderAlpha),
            ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = PLACEHOLDER_LABELS[placeholder]?.let { stringResource(it) } ?: placeholder,
                style = MaterialTheme.typography.labelMedium,
                color = chipColor.copy(alpha = textAlpha),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            )
        }
    }
}
