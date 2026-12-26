package com.kingpaging.qwelcome.ui.components

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * The app has two kinds of buzz, and a tap gives one of them at most. They tell the result without a look
 * at the screen, so a press alone does not buzz. Below Android 11 Compose uses a light and a heavy one.
 */
internal fun HapticFeedback.worked() = performHapticFeedback(HapticFeedbackType.Confirm)

/** Something is missing or did not work. See [worked]. */
internal fun HapticFeedback.failed() = performHapticFeedback(HapticFeedbackType.Reject)
