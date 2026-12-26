@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private const val DISABLED_CONTENT_ALPHA = 0.38f

enum class NeonButtonStyle {
    PRIMARY,
    SECONDARY,
    TERTIARY,
}

@Composable
fun NeonButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    style: NeonButtonStyle = NeonButtonStyle.PRIMARY,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val visuals = neonButtonVisuals(style, enabled, color, colorScheme)

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = visuals.containerColor,
                contentColor = visuals.contentColor,
                disabledContainerColor = visuals.disabledContainerColor,
                disabledContentColor = colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA),
            ),
        border =
            if (visuals.borderWidth > 0.dp) {
                BorderStroke(visuals.borderWidth, color.copy(alpha = visuals.borderAlpha))
            } else {
                null
            },
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
        modifier = modifier.heightIn(min = 48.dp),
        contentPadding = contentPadding,
        content = content,
    )
}

/** For the one button in a bar at the top, such as Add and Save. Material would paint it like information. */
@Composable
internal fun topBarButtonColors() =
    ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )
