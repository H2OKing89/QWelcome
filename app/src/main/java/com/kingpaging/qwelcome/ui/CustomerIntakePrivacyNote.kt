@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.NeonNote

private const val FADE_OUT_MILLIS = 100
private const val CLOSE_MILLIS = 200

/**
 * Says why the form is empty after the privacy limit cleared it. The note closes, together with the
 * gap below it, when the next detail is typed.
 */
@Composable
internal fun CustomerIntakePrivacyNote(
    visible: Boolean,
    scrollState: ScrollState,
) {
    var height by remember { mutableIntStateOf(0) }
    // The box measures the note because it stays when the note has gone. AnimatedVisibility is thrown
    // away without a last measurement, which is the only one when animations are switched off.
    Box(
        Modifier.onSizeChanged { size ->
            // Whatever the closing note gives up comes off the scroll position, so the field being
            // typed in stays on screen with large text. A raw delta, because it has to land in the
            // same layout pass; an ordinary scroll would follow one frame later.
            val closedBy = height - size.height
            height = size.height
            if (closedBy > 0) scrollState.dispatchRawDelta(-closedBy.toFloat())
        },
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = EnterTransition.None,
            exit = fadeOut(tween(FADE_OUT_MILLIS)) + shrinkVertically(tween(CLOSE_MILLIS)),
        ) {
            NeonNote(
                title = stringResource(R.string.intake_privacy_note_title),
                text = stringResource(R.string.intake_privacy_note_rule),
                icon = Icons.Filled.Security,
                announce = visible,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}
