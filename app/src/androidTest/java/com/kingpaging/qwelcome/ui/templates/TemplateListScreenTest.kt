package com.kingpaging.qwelcome.ui.templates

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.MAX_TEMPLATE_NAME_LENGTH
import com.kingpaging.qwelcome.data.NEW_TEMPLATE_ID
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.SharedFiles
import com.kingpaging.qwelcome.data.SharedRead
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateText
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListUiState
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class TemplateListScreenTest {
    private companion object {
        const val PERSISTENCE_TIMEOUT_MILLIS = 5_000L
    }

    @get:Rule
    val composeRule = createComposeRule()

    private val openedTemplateId = AtomicReference<String?>(null)
    private val templatesChosen = AtomicInteger()
    private lateinit var appContext: Context
    private lateinit var viewModel: TemplateListViewModel
    private lateinit var haptic: FakeHapticFeedback

    private val englishTemplate =
        Template(
            id = "english-template",
            name = "English Install",
            content = "Welcome {{ customer_name }} to your new network {{ ssid }}.",
            tags = listOf("English", "Install"),
        )
    private val spanishTemplate =
        Template(
            id = "spanish-template",
            name = "Spanish Repair",
            content = "Hola {{ customer_name }}, repararemos {{ ssid }}.",
            tags = listOf("Spanish", "Repair"),
        )

    private val navigator = FakeNavigator()
    private val openedAddPages = mutableListOf<Boolean>()

    @Before
    fun setup() {
        openedTemplateId.set(null)
        appContext = ApplicationProvider.getApplicationContext()
        haptic = FakeHapticFeedback()
    }

    @After
    fun tearDown() =
        runBlocking {
            if (::appContext.isInitialized) {
                appContext.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
            }
            Unit
        }

    @Test
    fun addMenu_opensEditorClipboardAndFile() {
        setScreenContent()

        fun choose(labelResId: Int) {
            composeRule
                .onNodeWithContentDescription(appContext.getString(R.string.content_desc_add_template))
                .assertIsDisplayed()
                .performClick()
            composeRule.onNodeWithText(appContext.getString(labelResId)).performClick()
            composeRule.waitForIdle()
        }
        choose(R.string.action_paste_template)
        choose(R.string.action_open_template_file)
        assertEquals(listOf(true, false), openedAddPages)
        choose(R.string.action_write_template)

        composeRule.waitUntil { openedTemplateId.get() != null }
        assertEquals(NEW_TEMPLATE_ID, openedTemplateId.get())
    }

    private fun chooseInCardMenu(
        template: Template,
        labelResId: Int,
    ) {
        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, template.name),
            ).performClick()
        composeRule.onNodeWithText(appContext.getString(labelResId)).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun shareAsText_opensTheShareSheetWithTheWholeTemplate() {
        setScreenContent()

        chooseInCardMenu(spanishTemplate, R.string.action_share_more)
        composeRule.onNodeWithText(appContext.getString(R.string.share_as_text)).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { navigator.shareCalls.isNotEmpty() }
        val shared = navigator.shareCalls.single().message
        assertEquals(spanishTemplate.content, TemplateText.read(shared).single().content)
    }

    @Test
    fun shareWindow_sendsTheTickedTemplatesAsOneFileThatCanBeReadBack() {
        setScreenContent()
        chooseInCardMenu(spanishTemplate, R.string.action_share_more)
        val asText = composeRule.onNodeWithText(appContext.getString(R.string.share_as_text))
        asText.assertIsEnabled()

        composeRule.onNode(hasText(englishTemplate.name) and isToggleable()).performClick()
        asText.assertIsNotEnabled()
        composeRule
            .onNodeWithText(appContext.resources.getQuantityString(R.plurals.share_as_file, 2, 2))
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { navigator.fileCalls.isNotEmpty() }
        val file = navigator.fileCalls.single()
        val text = appContext.contentResolver.openInputStream(file.uri)!!.use { it.reader().readText() }
        val repository = ImportExportRepository(SettingsStore(appContext), AndroidResourceProvider(appContext))
        val read = runBlocking { repository.readShared(text) } as SharedRead.Templates
        assertEquals(setOf(englishTemplate.name, spanishTemplate.name), read.templates.map { it.name }.toSet())
        assertFalse(spanishTemplate.tags.any { it in text.replace(spanishTemplate.name, "") })
        assertTrue(file.fileName.endsWith(".json"))
    }

    @Test
    fun screen_rendersSuppliedStateWithoutViewModel() {
        composeRule.setContent {
            CyberpunkTheme {
                TemplateListScreen(
                    uiState =
                        TemplateListUiState(
                            templates = listOf(englishTemplate),
                            activeTemplateId = englishTemplate.id,
                            isLoading = false,
                        ),
                    snackbarHostState = SnackbarHostState(),
                    onBack = {},
                    onOpenEditor = {},
                    onAddTemplates = {},
                    onDeleteTemplate = {},
                    onDismissDeleteConfirmation = {},
                    onUpdateTagFilter = {},
                    onClearTagFilter = {},
                    onRenameTemplate = { _, _ -> },
                    onUpdateSearchQuery = {},
                    onDismissTemplateLimitWarning = {},
                    onSetActiveTemplate = {},
                    onDuplicateAndEdit = {},
                    onDuplicateTemplate = {},
                    onShareAsText = {},
                    onShareAsFile = {},
                    onShowDeleteConfirmation = {},
                )
            }
        }

        composeRule.onNodeWithText(englishTemplate.name).assertIsDisplayed()
    }

    @Test
    fun activeTemplate_isPinnedFirstAndLabeled() {
        setScreenContent(activeTemplateId = englishTemplate.id)

        val activeTop =
            composeRule
                .onNodeWithText(englishTemplate.name)
                .fetchSemanticsNode()
                .boundsInRoot.top
        val defaultTop =
            composeRule
                .onNodeWithText("Default")
                .fetchSemanticsNode()
                .boundsInRoot.top

        assertTrue(activeTop < defaultTop)
        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.content_desc_active_template))
            .assertIsDisplayed()
    }

    @Test
    fun wholeCardTap_activatesInactiveTemplate() {
        setScreenContent(activeTemplateId = englishTemplate.id)

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, "Default"),
            ).performClick()

        composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
            viewModel.uiState.value.activeTemplateId == DEFAULT_TEMPLATE_ID
        }
        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, "Default"),
            ).assertIsSelected()
        assertEquals("the intake form was not told", 1, templatesChosen.get())
    }

    @Test
    fun editOverflowAction_opensTheEditor() {
        setScreenContent()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, englishTemplate.name),
            ).performClick()
        composeRule.onNodeWithText(appContext.getString(R.string.action_edit_template)).performClick()
        composeRule.waitUntil { openedTemplateId.get() != null }
        assertEquals(englishTemplate.id, openedTemplateId.get())
    }

    @Test
    fun userTemplateOverflow_exposesAllSecondaryActions() {
        setScreenContent(activeTemplateId = englishTemplate.id)

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, englishTemplate.name),
            ).performClick()

        composeRule
            .onNodeWithText(appContext.getString(R.string.action_edit_template))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_rename_template))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_preview_template))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_duplicate_template))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_delete_template))
            .assertIsDisplayed()
    }

    @Test
    fun defaultOverflow_onlyExposesCustomizeAndPreview() {
        setScreenContent()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, "Default"),
            ).performClick()

        composeRule
            .onNodeWithText(appContext.getString(R.string.action_customize_copy))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_preview_template))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_rename_template))
            .assertDoesNotExist()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_delete_template))
            .assertDoesNotExist()
    }

    @Test
    fun searchAndClear_restoreTemplateResults() {
        setScreenContent()
        val query = "No matching template"
        val searchField =
            composeRule.onNode(
                hasSetTextAction() and
                    hasContentDescription(
                        appContext.getString(R.string.content_desc_search_templates),
                    ),
            )

        searchField.performTextInput(query)
        composeRule
            .onNodeWithText(appContext.getString(R.string.text_no_templates_match, query))
            .assertIsDisplayed()

        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.content_desc_clear_search))
            .performClick()

        composeRule.onNodeWithText(englishTemplate.name).assertIsDisplayed()
        composeRule
            .onNodeWithText(appContext.getString(R.string.text_no_templates_match, query))
            .assertDoesNotExist()
    }

    @Test
    fun searchImeAction_clearsFocus() {
        setScreenContent()
        val searchField =
            composeRule.onNode(
                hasSetTextAction() and
                    hasContentDescription(
                        appContext.getString(R.string.content_desc_search_templates),
                    ),
            )

        searchField.performClick().assertIsFocused()
        searchField.performTextInput("English")
        searchField.performImeAction()

        searchField.assertIsNotFocused()
    }

    @Test
    fun tagSheet_appliesMultipleFiltersWithOrSemanticsAndClears() {
        setScreenContent()
        val builtInTemplateName =
            viewModel.uiState.value.templates
                .first { it.id == DEFAULT_TEMPLATE_ID }
                .name

        composeRule.onNodeWithText(appContext.getString(R.string.label_tags)).performClick()
        composeRule.onNodeWithText("Install").performClick()
        composeRule.onNodeWithText("Repair").performClick()
        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.action_close))
            .performClick()

        composeRule
            .onNodeWithText(appContext.getString(R.string.label_tags_selected, 2))
            .assertIsDisplayed()
        composeRule.onNodeWithText(englishTemplate.name).assertIsDisplayed()
        composeRule.onNodeWithText(spanishTemplate.name).assertIsDisplayed()
        composeRule.onNodeWithText(builtInTemplateName).assertDoesNotExist()

        composeRule
            .onNodeWithText(appContext.getString(R.string.label_tags_selected, 2))
            .performClick()
        composeRule.onNodeWithText(appContext.getString(R.string.label_all_tags)).performClick()
        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.action_close))
            .performClick()
        assertTrue(
            viewModel.uiState.value.selectedTags
                .isEmpty(),
        )
    }

    @Test
    fun overflowTap_doesNotActivateInactiveTemplateOrRecordUse() {
        setScreenContent()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, englishTemplate.name),
            ).performClick()
        composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
            // Both come from storage, and the time of use can arrive just after the new selection.
            viewModel.uiState.value.activeTemplateId == englishTemplate.id &&
                englishTemplate.id in viewModel.uiState.value.templateLastUsedAt
        }
        val activeTemplateIdBefore = viewModel.uiState.value.activeTemplateId
        val usageBefore =
            viewModel.uiState.value.templateLastUsedAt
                .toMap()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, spanishTemplate.name),
            ).performClick()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_edit_template))
            .assertIsDisplayed()

        assertEquals(activeTemplateIdBefore, viewModel.uiState.value.activeTemplateId)
        assertEquals(usageBefore, viewModel.uiState.value.templateLastUsedAt)
    }

    @Test
    fun activeCardTap_isNoOp() {
        setScreenContent()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, englishTemplate.name),
            ).performClick()
        composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
            viewModel.uiState.value.activeTemplateId == englishTemplate.id &&
                englishTemplate.id in viewModel.uiState.value.templateLastUsedAt
        }
        val activeTemplateIdBefore = viewModel.uiState.value.activeTemplateId
        val usageBefore =
            viewModel.uiState.value.templateLastUsedAt
                .toMap()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, englishTemplate.name),
            ).performClick()
        composeRule.waitForIdle()

        assertEquals(activeTemplateIdBefore, viewModel.uiState.value.activeTemplateId)
        assertEquals(usageBefore, viewModel.uiState.value.templateLastUsedAt)
    }

    @Test
    fun longPressCard_opensFullPreview() {
        setScreenContent()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, englishTemplate.name),
            ).performTouchInput { longClick() }

        composeRule.onNodeWithText(appContext.getString(R.string.action_close)).assertIsDisplayed()
    }

    @Test
    fun renameDialog_validatesAndRenamesWithoutChangingContent() {
        setScreenContent()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, englishTemplate.name),
            ).performClick()
        composeRule.onNodeWithText(appContext.getString(R.string.action_rename_template)).performClick()

        val nameDescription = appContext.getString(R.string.content_desc_rename_template_name)
        composeRule.onAllNodesWithContentDescription(nameDescription).assertCountEquals(1)
        val nameField = composeRule.onNodeWithContentDescription(nameDescription)
        nameField.performTextClearance()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_rename_template))
            .assertIsNotEnabled()
        nameField.performTextInput("Priority Install")
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_rename_template))
            .performClick()

        composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
            viewModel.uiState.value.templates.any {
                it.id == englishTemplate.id &&
                    it.name == "Priority Install" &&
                    it.content == englishTemplate.content
            }
        }
    }

    @Test
    fun renameDialog_unchangedNameShowsHint() {
        setScreenContent()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, englishTemplate.name),
            ).performClick()
        composeRule.onNodeWithText(appContext.getString(R.string.action_rename_template)).performClick()

        composeRule
            .onNodeWithText(appContext.getString(R.string.hint_name_unchanged))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_rename_template))
            .assertIsNotEnabled()
    }

    @Test
    fun renameDialog_overLimitNameShowsCharacterCount() {
        setScreenContent()

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, englishTemplate.name),
            ).performClick()
        composeRule.onNodeWithText(appContext.getString(R.string.action_rename_template)).performClick()

        val nameField =
            composeRule.onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_rename_template_name),
            )
        val overLimitName = "A".repeat(MAX_TEMPLATE_NAME_LENGTH + 10)
        nameField.performTextReplacement(overLimitName)

        composeRule
            .onNodeWithText(
                appContext.getString(
                    R.string.text_template_name_character_count,
                    MAX_TEMPLATE_NAME_LENGTH,
                    MAX_TEMPLATE_NAME_LENGTH,
                ),
            ).assertIsDisplayed()
        nameField.assertTextContains("A".repeat(MAX_TEMPLATE_NAME_LENGTH))
    }

    @Test
    fun selectionSnackbar_undoRestoresPreviousTemplate() {
        setScreenContent(activeTemplateId = englishTemplate.id)

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, "Default"),
            ).performClick()
        val undoNodes = composeRule.onAllNodesWithText(appContext.getString(R.string.action_undo))
        composeRule.waitUntil { undoNodes.fetchSemanticsNodes().size == 1 }
        undoNodes.assertCountEquals(1).onFirst().performClick()

        composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
            viewModel.uiState.value.activeTemplateId == englishTemplate.id
        }
    }

    @Test
    fun secondSelection_replacesTheFirstUndoBar() {
        setScreenContent()
        val bars =
            listOf(englishTemplate, spanishTemplate).map { template ->
                // Clicked without a position: on a small screen the first bar covers the second card.
                composeRule.onNodeWithTag(TEMPLATE_LIST_TEST_TAG).performScrollToNode(hasText(template.name))
                composeRule
                    .onNodeWithContentDescription(
                        appContext.getString(R.string.content_desc_use_named_template, template.name),
                    ).performSemanticsAction(SemanticsActions.OnClick)
                val bar =
                    composeRule.onAllNodesWithText(
                        appContext.getString(R.string.toast_template_active, template.name),
                    )
                composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
                    bar.fetchSemanticsNodes().size == 1
                }
                bar
            }

        // An older Undo is refused by the store, so its bar must not come back or stay.
        bars.first().assertCountEquals(0)
    }

    @Test
    fun invalidCard_isBlockedAndFixOpensEditor() {
        val invalidTemplate =
            Template(
                id = "invalid-template",
                name = "Needs Fix",
                content = "Missing required variables",
            )
        setScreenContent(templates = listOf(englishTemplate, invalidTemplate))

        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.content_desc_invalid_template))
            .assertIsDisplayed()
        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, invalidTemplate.name),
            ).performClick()
        composeRule.onNodeWithText(appContext.getString(R.string.action_fix)).assertIsDisplayed()
        assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes)
        composeRule.onNodeWithText(appContext.getString(R.string.action_fix)).performClick()

        composeRule.waitUntil { openedTemplateId.get() != null }
        assertEquals(invalidTemplate.id, openedTemplateId.get())
        assertEquals(DEFAULT_TEMPLATE_ID, viewModel.uiState.value.activeTemplateId)
        assertTrue(invalidTemplate.id !in viewModel.uiState.value.templateLastUsedAt)
    }

    @Test
    fun cardTags_showCompactOverflowMetadata() {
        val taggedTemplate =
            englishTemplate.copy(
                tags = listOf("Residential", "Install", "English", "Priority"),
            )
        setScreenContent(templates = listOf(taggedTemplate, spanishTemplate))

        composeRule.onNodeWithText("+2", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Residential", substring = true).assertIsDisplayed()
    }

    @Test
    fun selectingLastTemplate_keepsCardVisibleWhileSnackbarIsDisplayed() {
        val lastTemplate =
            Template(
                id = "last-template",
                name = "Last Template",
                content = "Welcome {{ customer_name }} to {{ ssid }}.",
            )
        val templates =
            List(11) { index ->
                englishTemplate.copy(id = "template-$index", name = "Template $index")
            } + lastTemplate
        setScreenContent(templates = templates)

        composeRule
            .onNodeWithTag(TEMPLATE_LIST_TEST_TAG)
            .performScrollToIndex(templates.lastIndex)
        val lastTemplateCard =
            composeRule.onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_use_named_template, lastTemplate.name),
            )
        lastTemplateCard.performClick()
        composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
            viewModel.uiState.value.activeTemplateId == lastTemplate.id
        }
        composeRule.waitForIdle()

        composeRule
            .onNodeWithText(
                appContext.getString(R.string.toast_template_active, lastTemplate.name),
            ).assertIsDisplayed()
        lastTemplateCard.assertIsDisplayed()
    }

    @Test
    fun searchingWithKeyboard_resizesResultsAndKeepsLastMatchReachable() {
        val templates =
            List(12) { index ->
                englishTemplate.copy(id = "install-$index", name = "Install $index")
            }
        setScreenContent(templates = templates)
        val results = composeRule.onNodeWithTag(TEMPLATE_LIST_TEST_TAG)
        val initialHeight = results.fetchSemanticsNode().boundsInRoot.height
        val search =
            composeRule.onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_search_templates),
            )

        search.performClick().performTextInput("Install")
        composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
            results.fetchSemanticsNode().boundsInRoot.height < initialHeight
        }
        results.performScrollToNode(hasText(templates.last().name))

        composeRule.onNodeWithText(templates.last().name).assertIsDisplayed()
        search.assertIsFocused()
    }

    @Test
    fun deletingActiveTemplate_explainsDefaultFallback() {
        setScreenContent(activeTemplateId = englishTemplate.id)

        composeRule
            .onNodeWithContentDescription(
                appContext.getString(R.string.content_desc_template_actions_named, englishTemplate.name),
            ).performClick()
        composeRule
            .onNodeWithText(appContext.getString(R.string.action_delete_template))
            .performClick()

        composeRule
            .onNodeWithText(
                appContext.getString(R.string.text_delete_active_template_confirm, englishTemplate.name),
            ).assertIsDisplayed()
    }

    private fun setScreenContent(
        templates: List<Template> = listOf(englishTemplate, spanishTemplate),
        activeTemplateId: String = DEFAULT_TEMPLATE_ID,
    ) {
        val store =
            runBlocking {
                appContext.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
                SettingsStore(appContext).also { settingsStore ->
                    settingsStore.saveTemplates(templates)
                    settingsStore.setActiveTemplate(activeTemplateId)
                }
            }
        viewModel =
            TemplateListViewModel(
                store,
                AndroidResourceProvider(appContext),
                ImportExportRepository(store, AndroidResourceProvider(appContext)),
                SharedFiles(appContext),
            )

        composeRule.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalHapticFeedback provides haptic,
                    LocalNavigator provides navigator,
                ) {
                    TemplateListRoute(
                        viewModel = viewModel,
                        onBack = {},
                        onOpenEditor = { openedTemplateId.set(it) },
                        onAddTemplates = { openedAddPages += it },
                        onTemplateChosen = { templatesChosen.incrementAndGet() },
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = PERSISTENCE_TIMEOUT_MILLIS) {
            !viewModel.uiState.value.isLoading
        }
        composeRule.waitForIdle()
    }
}
