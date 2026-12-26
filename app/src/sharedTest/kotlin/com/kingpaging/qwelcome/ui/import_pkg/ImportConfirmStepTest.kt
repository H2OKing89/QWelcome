package com.kingpaging.qwelcome.ui.import_pkg

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.BackupChange
import com.kingpaging.qwelcome.data.BackupReview
import com.kingpaging.qwelcome.data.BackupTemplate
import com.kingpaging.qwelcome.data.ExportedTechProfile
import com.kingpaging.qwelcome.data.FullBackup
import com.kingpaging.qwelcome.data.ImportValidationResult
import com.kingpaging.qwelcome.data.ImportWarning
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.testutil.asShown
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

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun review_saysWhatHappensToEachTemplateAndTheProfile() {
        val inUse = template("a", "Residential install", "New words for {{ customer_name }}, {{ ssid }}")
        val unchanged = template("b", "Repair visit", "Same words for {{ customer_name }}, {{ ssid }}")
        setReview(
            ImportValidationResult.ValidFullBackup(
                backup =
                    FullBackup(
                        techProfile = ExportedTechProfile(name = "Pat Sample", title = "Technician"),
                        templates = listOf(inUse, unchanged),
                    ),
                review =
                    BackupReview(
                        templates =
                            listOf(
                                BackupTemplate(inUse, BackupChange.REPLACES, isInUse = true),
                                BackupTemplate(unchanged, BackupChange.UNCHANGED),
                            ),
                        profile = BackupChange.REPLACES,
                        nameInUseAfterwards = "Night install",
                    ),
                warnings = emptyList(),
            ),
        )

        // Shown without a tap: whoever confirms has seen the words that customers get next.
        listOf(
            "Your profile becomes: Pat Sample, Technician",
            "Night install",
            "Replaces yours",
            "In use now",
            inUse.content.asShown(),
            "Unchanged",
        ).forEach { composeRule.onNodeWithText(it, useUnmergedTree = true).performScrollTo().assertIsDisplayed() }

        composeRule.onNodeWithText(unchanged.content.asShown()).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.add_show_text)).performScrollTo().performClick()
        composeRule.onNodeWithText(unchanged.content.asShown()).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun anEmptyProfile_isNotIncluded() {
        setReview(
            ImportValidationResult.ValidFullBackup(
                backup = FullBackup(techProfile = ExportedTechProfile(), templates = emptyList()),
                review = BackupReview(profile = null, nameInUseAfterwards = "Default"),
                warnings = emptyList(),
            ),
        )

        composeRule.onNodeWithText("Not included. Yours stays.").assertIsDisplayed()
    }

    @Test
    fun validationWarnings_areShownBeforeConfirming() {
        composeRule.setContent {
            CyberpunkTheme {
                ImportConfirmStep(
                    isLoading = false,
                    validationResult =
                        ImportValidationResult.ValidFullBackup(
                            backup = FullBackup(techProfile = ExportedTechProfile(), templates = emptyList()),
                            review = BackupReview(),
                            warnings =
                                listOf(
                                    ImportWarning.NewerVersion,
                                    ImportWarning.NeedsFixing("Welcome", TemplateProblems.of("{{ customer_name }}")),
                                ),
                        ),
                    onConfirm = {},
                    onCancel = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.import_warning_newer_version)).assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.import_warning_needs_fixing, "Welcome", "Missing: Network name"))
            .assertIsDisplayed()
    }

    @Test
    fun confirmAction_invokesCallback() {
        val confirmInvoked = AtomicBoolean(false)

        composeRule.setContent {
            CyberpunkTheme {
                ImportConfirmStep(
                    isLoading = false,
                    validationResult =
                        ImportValidationResult.ValidFullBackup(
                            backup = FullBackup(techProfile = ExportedTechProfile(), templates = emptyList()),
                            review = BackupReview(),
                            warnings = emptyList(),
                        ),
                    onConfirm = { confirmInvoked.set(true) },
                    onCancel = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.action_confirm)).performClick()

        assertTrue(confirmInvoked.get())
    }

    private fun setReview(validationResult: ImportValidationResult) {
        composeRule.setContent {
            CyberpunkTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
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

    private fun template(
        id: String,
        name: String,
        content: String,
    ) = Template(id = id, name = name, content = content)
}
