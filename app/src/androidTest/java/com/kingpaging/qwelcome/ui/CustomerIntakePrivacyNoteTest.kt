package com.kingpaging.qwelcome.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

private const val FIELD = "The field being typed in"

/** The note must not move the form when it leaves, with animations and with "Remove animations" switched on. */
@RunWith(Parameterized::class)
class CustomerIntakePrivacyNoteTest(
    animationScale: Float,
) {
    @get:Rule
    val composeRule =
        createAndroidComposeRule<ComponentActivity>(
            effectContext =
                object : MotionDurationScale {
                    override val scaleFactor = animationScale
                },
        )

    @Test
    fun closing_leavesTheFormWhereItIs() {
        // Scrolled far enough for the note to be out of sight, as it is while a lower field is typed in,
        // and not to the end, where the shorter form would hide a missing correction.
        val scrollState = ScrollState(initial = with(composeRule.density) { 400.dp.roundToPx() })
        var noteVisible by mutableStateOf(true)
        composeRule.setContent {
            CyberpunkTheme {
                Column(Modifier.size(width = 320.dp, height = 300.dp).verticalScroll(scrollState)) {
                    CustomerIntakePrivacyNote(visible = noteVisible, scrollState = scrollState)
                    Spacer(Modifier.height(500.dp))
                    Text(FIELD)
                    Spacer(Modifier.height(500.dp))
                }
            }
        }
        val scrollBefore = composeRule.runOnIdle { scrollState.value }
        val topBefore = composeRule.onNodeWithText(FIELD).getUnclippedBoundsInRoot().top

        composeRule.runOnIdle { noteVisible = false }

        assertEquals(
            topBefore.value,
            composeRule
                .onNodeWithText(FIELD)
                .getUnclippedBoundsInRoot()
                .top.value,
            1f,
        )
        assertTrue("the note took no space, so nothing was tested", scrollState.value < scrollBefore)
    }

    private companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "animation scale {0}")
        fun animationScales() = listOf(1f, 0f)
    }
}
