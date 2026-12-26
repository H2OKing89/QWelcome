package com.kingpaging.qwelcome.ui.export

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.export.ExportType
import com.kingpaging.qwelcome.viewmodel.export.ExportUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExportScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun screen_rendersSuppliedStateWithoutViewModel() {
        composeRule.setContent {
            CyberpunkTheme {
                ExportScreen(
                    uiState = ExportUiState(),
                    actions = exportActions(),
                )
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(R.string.title_export)).assertIsDisplayed()
    }

    @Test
    fun exportOptionCard_isDisabledWhileLoading() {
        composeRule.setContent {
            CyberpunkTheme {
                ExportOptionCard(
                    title = "Full backup",
                    description = "Export selected templates",
                    icon = Icons.Default.SettingsBackupRestore,
                    iconTint = Color.Red,
                    isLoading = true,
                    onClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Full backup").assertIsNotEnabled()
    }

    @Test
    fun exportResultSection_offersSaveAndShare() {
        val tapped = mutableListOf<String>()

        composeRule.setContent {
            CyberpunkTheme {
                ExportResultSection(
                    isReady = true,
                    exportType = ExportType.FULL_BACKUP,
                    templateCount = 0,
                    onShareRequested = { tapped += "share" },
                    onSaveToFileRequested = { tapped += "save" },
                )
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(R.string.action_save_to_file)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.action_share)).performClick()

        assertEquals(listOf("save", "share"), tapped)
    }

    private fun exportActions() =
        ExportActions(
            onBack = {},
            onFullBackupRequested = {},
            onShareRequested = {},
            onSaveToFileRequested = {},
        )
}
