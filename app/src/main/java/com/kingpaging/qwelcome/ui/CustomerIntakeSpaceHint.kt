package com.kingpaging.qwelcome.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.kingpaging.qwelcome.R
import kotlinx.coroutines.delay

private const val SPACE_HINT_DELAY_MILLIS = 700L

/**
 * The hint about spaces and hidden characters in [value], if it is time to show one. It waits for a
 * short pause, so the space before the next word does not make the line blink. Then it scrolls the
 * line into view, because SMS can be tapped while the button bar still covers it.
 */
@Composable
@StringRes
internal fun rememberSpaceHint(
    value: String,
    hasHiddenCharacter: Boolean,
    hasOuterSpace: Boolean,
    isFocused: Boolean,
    target: FormFieldFocusTarget,
): Int? {
    val hint =
        when {
            // First, because at an end of the value it can look like a space as well.
            hasHiddenCharacter -> R.string.intake_hidden_character_hint
            hasOuterSpace -> R.string.intake_outer_space_hint
            else -> null
        }
    var hasPaused by remember { mutableStateOf(false) }
    LaunchedEffect(value, hint) {
        if (hint != null && !hasPaused) delay(SPACE_HINT_DELAY_MILLIS)
        hasPaused = hint != null
    }
    val isVisible = hint != null && hasPaused
    LaunchedEffect(isVisible) {
        if (isVisible && isFocused) {
            withFrameNanos { }
            target.bringIntoViewRequester.bringIntoView()
        }
    }
    return hint.takeIf { isVisible }
}
