package com.kingpaging.qwelcome.ui.import_pkg

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.ExportedTechProfile
import com.kingpaging.qwelcome.data.FullBackup
import com.kingpaging.qwelcome.data.ImportValidationResult
import com.kingpaging.qwelcome.data.ImportWarning
import com.kingpaging.qwelcome.data.TemplatePack
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class ImportConfirmStepTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun templatePackReview_saysThatNothingElseIsDeleted() {
        setReview(
            ImportValidationResult.ValidTemplatePack(
                pack = TemplatePack(templates = emptyList()),
                conflicts = emptyList(),
                warnings = emptyList(),
            ),
        )

        composeRule
            .onNodeWithText(
                "The templates in this file are added. A template you already have is replaced by the version in " +
                    "this file. Nothing else is deleted.",
            ).assertIsDisplayed()
    }

    @Test
    fun fullBackupReview_saysThatProfileAndMessageInUseAreReplaced() {
        setReview(
            ImportValidationResult.ValidFullBackup(
                backup = FullBackup(techProfile = ExportedTechProfile(name = "Sam Lee"), templates = emptyList()),
                conflicts = emptyList(),
                warnings = emptyList(),
            ),
        )

        composeRule
            .onNodeWithText(
                "The templates in this file are added. A template you already have is replaced by the version in " +
                    "this file. Your profile and the message in use are replaced too. Nothing else is deleted.",
            ).assertIsDisplayed()
    }

    @Test
    fun validationWarnings_areShownBeforeConfirming() {
        composeRule.setContent {
            CyberpunkTheme {
                ImportConfirmStep(
                    isLoading = false,
                    validationResult =
                        ImportValidationResult.ValidTemplatePack(
                            pack = TemplatePack(templates = emptyList()),
                            conflicts = emptyList(),
                            warnings =
                                listOf(
                                    ImportWarning.NewerVersion(importVersion = 2, supportedVersion = 1),
                                    ImportWarning.NeedsFixing("Welcome", TemplateProblems.of("{{ customer_name }}")),
                                ),
                        ),
                    onConfirm = {},
                    onCancel = {},
                )
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(R.string.import_warning_newer_version, 2, 1)).assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.import_warning_needs_fixing, "Welcome", "Missing: ssid"))
            .assertIsDisplayed()
    }

    @Test
    fun confirmAction_invokesCallbackForTemplatePack() {
        val confirmInvoked = AtomicBoolean(false)

        composeRule.setContent {
            CyberpunkTheme {
                ImportConfirmStep(
                    isLoading = false,
                    validationResult =
                        ImportValidationResult.ValidTemplatePack(
                            pack = TemplatePack(templates = emptyList()),
                            conflicts = emptyList(),
                            warnings = emptyList(),
                        ),
                    onConfirm = { confirmInvoked.set(true) },
                    onCancel = {},
                )
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(R.string.action_confirm)).performClick()

        assertTrue(confirmInvoked.get())
    }

    private fun setReview(validationResult: ImportValidationResult) {
        composeRule.setContent {
            CyberpunkTheme {
                ImportConfirmStep(
                    isLoading = false,
                    validationResult = validationResult,
                    onConfirm = {},
                    onCancel = {},
                )
            }
        }
    }
}
