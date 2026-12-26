package com.kingpaging.qwelcome.testutil

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** Records each buzz. Provide it through LocalHapticFeedback. */
class FakeHapticFeedback : HapticFeedback {
    val buzzes = mutableListOf<HapticFeedbackType>()

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        buzzes += hapticFeedbackType
    }
}
