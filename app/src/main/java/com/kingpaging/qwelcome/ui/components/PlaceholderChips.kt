@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.ui.theme.LocalDarkTheme

private object PlaceholderLabels {
    private val shortLabelResources =
        mapOf(
            MessageTemplate.KEY_CUSTOMER_NAME to R.string.label_placeholder_customer,
            MessageTemplate.KEY_SSID to R.string.label_placeholder_ssid,
            MessageTemplate.KEY_PASSWORD to R.string.label_placeholder_password,
            MessageTemplate.KEY_ACCOUNT_NUMBER to R.string.label_placeholder_account_number,
            MessageTemplate.KEY_TECH_SIGNATURE to R.string.label_placeholder_signature,
        )

    @Composable
    fun getShortLabel(placeholder: String): String {
        val labelResource = shortLabelResources[placeholder]
        return if (labelResource != null) {
            stringResource(labelResource)
        } else {
            placeholder.removePrefix("{{ ").removeSuffix(" }}")
        }
    }
}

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
    val haptic = LocalHapticFeedback.current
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
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = chipColor.copy(alpha = containerAlpha),
        border =
            BorderStroke(
                width = borderWidth,
                color = chipColor.copy(alpha = borderAlpha),
            ),
    ) {
        Text(
            text = PlaceholderLabels.getShortLabel(placeholder),
            style = MaterialTheme.typography.labelMedium,
            color = chipColor.copy(alpha = textAlpha),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        )
    }
}
