@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.LocalCyberColors
import com.kingpaging.qwelcome.util.PhoneUtils

private const val LARGE_FONT_SCALE = 1.3f
private val RoomForIcons = 340.dp

/**
 * Persistent actions; validation and external handoff remain owned by the route. While the keyboard is
 * open, Share and Copy step aside, so that more of the form is in view.
 */
@Composable
internal fun CustomerIntakeActionBar(
    customerPhone: String,
    copySuccess: Boolean,
    onSmsClick: () -> Unit,
    onShowQrClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyClick: () -> Unit,
    keyboardOpen: Boolean = isKeyboardOpen(),
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier =
                        Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    MainActions(customerPhone, keyboardOpen, onSmsClick, onShowQrClick)
                    if (!keyboardOpen) ShareAndCopy(copySuccess, onShareClick, onCopyClick)
                }
            }
        }
    }
}

/** Not the height itself, which changes with every frame while the keyboard slides in. */
@Composable
private fun isKeyboardOpen(): Boolean {
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime
    return remember(density, keyboard) { derivedStateOf { keyboard.getBottom(density) > 0 } }.value
}

@Composable
private fun MainActions(
    customerPhone: String,
    keyboardOpen: Boolean,
    onSmsClick: () -> Unit,
    onShowQrClick: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    if (fontScale > LARGE_FONT_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TextAction(customerPhone, showIcon = false, onSmsClick, Modifier.fillMaxWidth())
            // Two tall buttons and the keyboard would leave no room for the field that is typed in.
            if (!keyboardOpen) QrAction(showIcon = true, onShowQrClick, Modifier.fillMaxWidth())
        }
        return
    }
    BoxWithConstraints {
        val showIcons = maxWidth >= RoomForIcons * fontScale
        Row(
            // Both as tall as the taller one.
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextAction(
                customerPhone,
                showIcons,
                onSmsClick,
                Modifier.weight(TEXT_WEIGHT).fillMaxHeight(),
            )
            QrAction(showIcons, onShowQrClick, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

private const val TEXT_WEIGHT = 1.75f
private val CompactPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)

/** Names the number, so that a wrong one is noticed before Messages opens. */
@Composable
private fun TextAction(
    customerPhone: String,
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    NeonButton(onClick = onClick, modifier = modifier, contentPadding = CompactPadding) {
        if (showIcon) ActionIcon(Icons.AutoMirrored.Filled.Send)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.action_sms))
            if (PhoneUtils.isValid(customerPhone)) Text(PhoneUtils.format(customerPhone), softWrap = false)
        }
    }
}

@Composable
private fun QrAction(
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    NeonButton(
        onClick = onClick,
        modifier = modifier,
        glowColor = MaterialTheme.colorScheme.tertiary,
        style = NeonButtonStyle.SECONDARY,
        contentPadding = CompactPadding,
    ) {
        if (showIcon) ActionIcon(Icons.Filled.QrCode2)
        Text(stringResource(R.string.action_show_qr))
    }
}

@Composable
private fun ActionIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
}

@Composable
private fun ShareAndCopy(
    copySuccess: Boolean,
    onShareClick: () -> Unit,
    onCopyClick: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
    ) {
        TextButton(
            onClick = onShareClick,
            modifier = Modifier.sizeIn(minHeight = 48.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_share))
        }
        TextButton(
            onClick = onCopyClick,
            modifier = Modifier.sizeIn(minHeight = 48.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            colors =
                ButtonDefaults.textButtonColors(
                    contentColor =
                        if (copySuccess) {
                            LocalCyberColors.current.success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                ),
        ) {
            Icon(
                if (copySuccess) Icons.Filled.Check else Icons.Filled.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(if (copySuccess) R.string.action_copied else R.string.action_copy),
                // Only the confirmation is announced, not the label changing back to Copy.
                modifier = Modifier.semantics { if (copySuccess) liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Preview(name = "Phone", widthDp = 411)
@Preview(name = "Narrow", widthDp = 320, fontScale = 1.3f)
@Preview(name = "Narrow, large text", widthDp = 320, fontScale = 2f)
@Composable
private fun CustomerIntakeActionBarPreview() {
    CyberpunkTheme(darkTheme = true) {
        CustomerIntakeActionBar(
            customerPhone = "(502) 555-0123",
            copySuccess = false,
            onSmsClick = {},
            onShowQrClick = {},
            onShareClick = {},
            onCopyClick = {},
        )
    }
}
