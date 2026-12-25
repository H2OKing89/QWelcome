@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowOverflow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.ui.theme.LocalDarkTheme

@Composable
fun PlaceholderChip(
    text: String,
    modifier: Modifier = Modifier,
    isRequired: Boolean = false,
) {
    val isDark = LocalDarkTheme.current
    val colorScheme = MaterialTheme.colorScheme
    val chipColor = if (isRequired) colorScheme.primary else colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color =
            if (isDark) {
                chipColor.copy(alpha = 0.15f)
            } else {
                chipColor.copy(alpha = 0.1f)
            },
        border =
            BorderStroke(
                width = 0.5.dp,
                color = chipColor.copy(alpha = if (isDark) 0.4f else 0.3f),
            ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = chipColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceholderChipsRow(
    placeholders: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        placeholders.forEach { (placeholder, _) ->
            PlaceholderChip(
                text = placeholder,
                isRequired = placeholder in Template.REQUIRED_PLACEHOLDERS,
            )
        }
    }
}

object PlaceholderLabels {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollapsiblePlaceholderChips(
    placeholders: List<Pair<String, String>>,
    onChipClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    collapsedMaxRows: Int = 2,
    showOverflowToggle: Boolean = true,
) {
    // Preserve the user's expanded placeholder list across configuration changes.
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    @Suppress("DEPRECATION")
    val overflow =
        if (showOverflowToggle && !isExpanded && collapsedMaxRows > 0) {
            FlowRowOverflow.expandIndicator {
                PlaceholderOverflowToggle(
                    isExpanded = false,
                    onClick = { isExpanded = true },
                )
            }
        } else {
            FlowRowOverflow.Clip
        }

    Column(modifier = modifier) {
        @Suppress("DEPRECATION")
        FlowRow(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            maxLines = if (!isExpanded && collapsedMaxRows > 0) collapsedMaxRows else Int.MAX_VALUE,
            overflow = overflow,
        ) {
            placeholders.forEach { (placeholder, _) ->
                InteractivePlaceholderChip(
                    placeholder = placeholder,
                    onClick = { onChipClick(placeholder) },
                    isRequired = placeholder in Template.REQUIRED_PLACEHOLDERS,
                )
            }
        }

        if (showOverflowToggle && isExpanded && collapsedMaxRows > 0) {
            PlaceholderOverflowToggle(
                isExpanded = true,
                onClick = { isExpanded = false },
                modifier =
                    Modifier
                        .align(Alignment.End)
                        .padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun PlaceholderOverflowToggle(
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NeonButton(
        onClick = onClick,
        style = NeonButtonStyle.TERTIARY,
        modifier = modifier,
    ) {
        Text(
            if (isExpanded) {
                stringResource(R.string.action_less)
            } else {
                stringResource(R.string.action_more)
            },
            style = MaterialTheme.typography.labelSmall,
        )
        Icon(
            if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription =
                if (isExpanded) {
                    stringResource(R.string.content_desc_show_less_placeholders)
                } else {
                    stringResource(R.string.content_desc_show_more_placeholders)
                },
            modifier = Modifier.size(16.dp),
        )
    }
}
