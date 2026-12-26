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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.PhoneUtils

private const val LARGE_FONT_SCALE = 1.3f
private val RoomForIcons = 352.dp

/** Below this the number goes under the word Text instead of being cut off. */
private val RoomForOneLine = 320.dp

/**
 * Persistent actions; validation and external handoff remain owned by the route. All in one row that
 * stays as it is when the keyboard opens or closes, so nothing jumps.
 */
@Composable
internal fun CustomerIntakeActionBar(
    customerPhone: String,
    onSmsClick: () -> Unit,
    onShowQrClick: () -> Unit,
    onShareClick: () -> Unit,
    keyboardOpen: Boolean = isKeyboardOpen(),
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Actions(
                    customerPhone,
                    keyboardOpen,
                    onSmsClick,
                    onShowQrClick,
                    onShareClick,
                    Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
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
private fun Actions(
    customerPhone: String,
    keyboardOpen: Boolean,
    onSmsClick: () -> Unit,
    onShowQrClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    if (fontScale > LARGE_FONT_SCALE) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextAction(customerPhone, showIcon = false, onSmsClick, Modifier.fillMaxWidth(), oneLine = true)
            // Two tall buttons and the keyboard would leave no room for the field that is typed in.
            if (!keyboardOpen) {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QrAction(showIcon = true, onShowQrClick, Modifier.weight(1f).fillMaxHeight())
                    ShareAction(onShareClick, Modifier.fillMaxHeight())
                }
            }
        }
        return
    }
    BoxWithConstraints(modifier) {
        val showIcons = maxWidth >= RoomForIcons * fontScale
        val oneLine = maxWidth >= RoomForOneLine * fontScale
        Row(
            // All as tall as the tallest one.
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextAction(
                customerPhone,
                showIcons,
                onSmsClick,
                oneLine = oneLine,
                modifier = Modifier.weight(TEXT_WEIGHT).fillMaxHeight(),
            )
            QrAction(showIcons, onShowQrClick, Modifier.weight(1f).fillMaxHeight())
            ShareAction(onShareClick, Modifier.fillMaxHeight())
        }
    }
}

private const val TEXT_WEIGHT = 1.75f
private val CompactPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
private val TightPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)

/** Names the number, so that a wrong one is noticed before Messages opens. */
@Composable
private fun TextAction(
    customerPhone: String,
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    oneLine: Boolean,
) {
    NeonButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = if (oneLine) CompactPadding else TightPadding,
    ) {
        if (showIcon) ActionIcon(Icons.AutoMirrored.Filled.Send)
        val number = customerPhone.takeIf(PhoneUtils::isValid)?.let(PhoneUtils::format)
        if (oneLine) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.action_sms))
                if (number != null) Text(number, softWrap = false)
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                // Two empty lines, so that the buttons do not grow when the number is complete.
                Column {
                    Text("")
                    Text("")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.action_sms))
                    if (number != null) Text(number, softWrap = false)
                }
            }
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

/** Rarely used, so it is the smallest. Android's own window behind it can copy the message as well. */
@Composable
private fun ShareAction(
    onClick: () -> Unit,
    modifier: Modifier,
) {
    NeonButton(
        onClick = onClick,
        modifier = modifier.width(48.dp),
        glowColor = MaterialTheme.colorScheme.tertiary,
        style = NeonButtonStyle.SECONDARY,
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(
            Icons.Filled.Share,
            contentDescription = stringResource(R.string.action_share),
            modifier = Modifier.size(20.dp),
        )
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
            onSmsClick = {},
            onShowQrClick = {},
            onShareClick = {},
        )
    }
}
