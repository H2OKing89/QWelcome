package com.kingpaging.qwelcome.ui.export

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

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
                    title = "Full Backup",
                    description = "Export selected templates",
                    icon = Icons.Default.Backup,
                    iconTint = Color.Red,
                    isLoading = true,
                    onClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Full Backup").assertIsNotEnabled()
    }

    @Test
    fun exportResultSection_copyActionInvokesCallback() {
        val copyInvoked = AtomicBoolean(false)

        composeRule.setContent {
            CyberpunkTheme {
                ExportResultSection(
                    exportedJson = "{\"templates\":[]}",
                    exportType = ExportType.FULL_BACKUP,
                    templateCount = 0,
                    recentShareTargets = emptyList(),
                    onShareToPackageRequested = {},
                    onCopy = { copyInvoked.set(true) },
                    onShareRequested = {},
                    onSaveToFileRequested = {},
                )
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(R.string.action_copy)).performClick()

        assertTrue(copyInvoked.get())
    }

    private fun exportActions() =
        ExportActions(
            onBack = {},
            onFullBackupRequested = {},
            onShareToPackageRequested = {},
            onCopy = {},
            onShareRequested = {},
            onSaveToFileRequested = {},
        )
}
