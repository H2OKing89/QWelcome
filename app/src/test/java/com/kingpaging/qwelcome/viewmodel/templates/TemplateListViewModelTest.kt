package com.kingpaging.qwelcome.viewmodel.templates

import android.net.Uri
import app.cash.turbine.test
import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.MAX_TEMPLATE_NAME_LENGTH
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.SharedFiles
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.data.TemplateSelectionChange
import com.kingpaging.qwelcome.data.TemplateSelectionResult
import com.kingpaging.qwelcome.data.TemplateText
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TemplateListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mockStore = mockk<SettingsStore>(relaxed = true)
    private val resourceProvider = FakeResourceProvider()
    private lateinit var vm: TemplateListViewModel

    private val defaultTemplate =
        Template(
            id = DEFAULT_TEMPLATE_ID,
            name = "Default Welcome",
            content = "Hello {{ customer_name }}, SSID: {{ ssid }}",
        )
    private val userTemplate =
        Template(
            id = "650e8400-e29b-41d4-a716-446655440001",
            name = "Custom Template",
            content = "Hi {{ customer_name }}, your SSID is {{ ssid }}",
        )

    private val sharedFiles = mockk<SharedFiles>()

    private fun newViewModel() =
        TemplateListViewModel(
            mockStore,
            resourceProvider,
            ImportExportRepository(mockStore, resourceProvider, UnconfinedTestDispatcher()),
            sharedFiles,
        )

    @Before
    fun setup() {
        coEvery { mockStore.getAllTemplates() } returns listOf(defaultTemplate, userTemplate)
        coEvery { mockStore.getUserTemplates() } returns listOf(userTemplate)
        every { mockStore.allTemplatesFlow } returns flowOf(listOf(defaultTemplate, userTemplate))
        every { mockStore.activeTemplateIdFlow } returns flowOf(DEFAULT_TEMPLATE_ID)
        every { mockStore.templateLastUsedFlow } returns flowOf(emptyMap())
        every { mockStore.defaultTemplateContent } returns defaultTemplate.content
        coEvery { mockStore.setActiveTemplate(any()) } answers {
            val templateId = firstArg<String>()
            val template =
                listOf(defaultTemplate, userTemplate).firstOrNull { it.id == templateId }
                    ?: return@answers TemplateSelectionResult.NotFound(templateId)
            TemplateSelectionResult.Selected(
                template = template,
                change =
                    TemplateSelectionChange(
                        selectedTemplateId = templateId,
                        selectedLastUsedAt = 100L,
                        previousActiveTemplateId = DEFAULT_TEMPLATE_ID,
                        previousSelectedLastUsedAt = null,
                    ),
            )
        }
        vm = newViewModel()
    }

    @Test
    fun `init collects templates from store`() =
        runTest {
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(2, state.templates.size)
            assertEquals(DEFAULT_TEMPLATE_ID, state.activeTemplateId)
            assertEquals(false, state.isLoading)
        }

    @Test
    fun `new destination instance reloads persisted templates without transient filters`() =
        runTest {
            advanceUntilIdle()
            vm.updateSearchQuery("Custom")
            vm.updateTagFilter("Install")

            val restoredViewModel = newViewModel()
            advanceUntilIdle()

            val state = restoredViewModel.uiState.value
            assertEquals(listOf(defaultTemplate, userTemplate), state.templates)
            assertEquals("", state.searchQuery)
            assertTrue(state.selectedTags.isEmpty())
        }

    @Test
    fun `init propagates non-empty template recency`() =
        runTest {
            val recency = mapOf(userTemplate.id to 123L)
            every { mockStore.templateLastUsedFlow } returns flowOf(recency)
            vm = newViewModel()

            advanceUntilIdle()

            assertEquals(recency, vm.uiState.value.templateLastUsedAt)
        }

    @Test
    fun `renameTemplate caps persisted names at shared limit`() =
        runTest {
            val cappedName = "a".repeat(MAX_TEMPLATE_NAME_LENGTH)
            val overlongName = cappedName + "b"
            coEvery { mockStore.getTemplate(userTemplate.id) } returns userTemplate

            vm.renameTemplate(userTemplate.id, overlongName)
            advanceUntilIdle()

            coVerify(exactly = 1) { mockStore.saveTemplate(match { it.name == cappedName }) }
        }

    @Test
    fun `setActiveTemplate calls store and emits event`() =
        runTest {
            vm.events.test {
                vm.setActiveTemplate("650e8400-e29b-41d4-a716-446655440001")
                advanceUntilIdle()

                coVerify { mockStore.setActiveTemplate("650e8400-e29b-41d4-a716-446655440001") }

                val event = awaitItem()
                assertTrue(event is TemplateListEvent.ActiveTemplateChanged)
                assertEquals("Custom Template", (event as TemplateListEvent.ActiveTemplateChanged).template.name)
            }
        }

    @Test
    fun `duplicateTemplate saves copy and emits TemplateDuplicated event`() =
        runTest {
            vm.events.test {
                vm.duplicateTemplate(userTemplate)
                advanceUntilIdle()

                coVerify { mockStore.saveTemplate(match { it.id != userTemplate.id }) }

                val event = awaitItem()
                assertTrue(event is TemplateListEvent.TemplateDuplicated)
            }
        }

    @Test
    fun `duplicateAndEdit emits duplicate event flagged to open editor`() =
        runTest {
            vm.events.test {
                vm.duplicateAndEdit(userTemplate)
                advanceUntilIdle()

                coVerify { mockStore.saveTemplate(match { it.id != userTemplate.id }) }
                val event = awaitItem() as TemplateListEvent.TemplateDuplicated
                assertTrue(event.openEditor)
                assertTrue(event.template.id != userTemplate.id)
            }
        }

    @Test
    fun `duplicateAndEdit emits editor events for rapid requests`() =
        runTest {
            vm.events.test {
                repeat(3) {
                    vm.duplicateAndEdit(userTemplate)
                }
                advanceUntilIdle()

                repeat(3) {
                    assertTrue((awaitItem() as TemplateListEvent.TemplateDuplicated).openEditor)
                }
            }
        }

    @Test
    fun `showDeleteConfirmation sets template in state`() {
        vm.showDeleteConfirmation(userTemplate)
        assertEquals(userTemplate, vm.uiState.value.showDeleteConfirmation)
    }

    @Test
    fun `dismissDeleteConfirmation clears confirmation`() {
        vm.showDeleteConfirmation(userTemplate)
        assertNotNull(vm.uiState.value.showDeleteConfirmation)

        vm.dismissDeleteConfirmation()
        assertNull(vm.uiState.value.showDeleteConfirmation)
    }

    @Test
    fun `updateTagFilter toggles selected tag`() {
        vm.updateTagFilter("Install")
        assertEquals(setOf("Install"), vm.uiState.value.selectedTags)

        vm.updateTagFilter("Install")
        assertTrue(
            vm.uiState.value.selectedTags
                .isEmpty(),
        )
    }

    @Test
    fun `filterAndOrderTemplates moves matching active template first and preserves remaining order`() {
        val templates =
            listOf(
                defaultTemplate,
                userTemplate,
                Template(id = "third", name = "Third", content = "Third message"),
            )

        val result =
            filterAndOrderTemplates(
                templates = templates,
                activeTemplateId = userTemplate.id,
                searchQuery = "",
                selectedTags = emptySet(),
            )

        assertEquals(listOf(userTemplate, defaultTemplate, templates[2]), result)
    }

    @Test
    fun `filterAndOrderTemplates does not reinsert active template excluded by search`() {
        val result =
            filterAndOrderTemplates(
                templates = listOf(defaultTemplate, userTemplate),
                activeTemplateId = userTemplate.id,
                searchQuery = "Default",
                selectedTags = emptySet(),
            )

        assertEquals(listOf(defaultTemplate), result)
    }

    @Test
    fun `filterAndOrderTemplates searches name and content but not tags ignoring case`() {
        val taggedTemplate = userTemplate.copy(tags = listOf("Residential"))
        val templates = listOf(defaultTemplate, taggedTemplate)

        assertEquals(
            listOf(taggedTemplate),
            filterAndOrderTemplates(templates, DEFAULT_TEMPLATE_ID, "CUSTOM TEMPLATE", emptySet()),
        )
        assertEquals(
            listOf(taggedTemplate),
            filterAndOrderTemplates(templates, DEFAULT_TEMPLATE_ID, "your ssid", emptySet()),
        )
        assertEquals(
            emptyList<Template>(),
            filterAndOrderTemplates(templates, DEFAULT_TEMPLATE_ID, "residential", emptySet()),
        )
    }

    @Test
    fun `filterAndOrderTemplates orders active then recent then stable`() {
        val neverUsed = userTemplate.copy(id = "never-used", name = "Never used")
        val older = userTemplate.copy(id = "older", name = "Older")
        val newer = userTemplate.copy(id = "newer", name = "Newer")

        val result =
            filterAndOrderTemplates(
                templates = listOf(neverUsed, older, defaultTemplate, newer),
                activeTemplateId = defaultTemplate.id,
                searchQuery = "",
                selectedTags = emptySet(),
                templateLastUsedAt = mapOf(older.id to 100L, newer.id to 200L),
            )

        assertEquals(listOf(defaultTemplate, newer, older, neverUsed), result)
    }

    @Test
    fun `a template is shared as text that can be read back`() =
        runTest {
            vm.events.test {
                vm.textToColleague(userTemplate.id)
                val forColleague = awaitItem() as TemplateListEvent.TextReady
                vm.shareAsText(userTemplate.id)
                val forOtherApps = awaitItem() as TemplateListEvent.TextReady

                assertTrue(forColleague.forMessages && !forOtherApps.forMessages)
                val read = TemplateText.read(forColleague.text).single()
                assertEquals(listOf(userTemplate.name, userTemplate.content), listOf(read.name, read.content))
            }
        }

    @Test
    fun `a file has a clean name and holds no more than the template`() =
        runTest {
            val content = slot<String>()
            val uri = mockk<Uri>()
            val name = "Hello-by-QKing-template_Custom-Template.json"
            coEvery { sharedFiles.write(name, capture(content)) } returns uri
            val withTag = userTemplate.copy(tags = listOf("Residential"), slug = "old_name")
            coEvery { mockStore.getUserTemplates() } returns listOf(withTag)
            coEvery { mockStore.getAllTemplates() } returns listOf(defaultTemplate, withTag)

            vm.events.test {
                vm.shareAsFile(listOf(withTag.id))
                val event = awaitItem() as TemplateListEvent.FileReady
                assertEquals(uri to name, event.uri to event.fileName)
            }
            assertTrue(userTemplate.content in content.captured)
            assertFalse("Residential" in content.captured || "old_name" in content.captured)
        }

    @Test
    fun `a template that the other phone would refuse is not shared`() =
        runTest {
            val long = userTemplate.copy(content = userTemplate.content + "x".repeat(10_000))
            coEvery { mockStore.getUserTemplates() } returns listOf(long)

            vm.events.test {
                vm.textToColleague(long.id)
                assertTrue(awaitItem() is TemplateListEvent.Error)
                vm.shareAsFile(listOf(long.id))
                assertTrue(awaitItem() is TemplateListEvent.Error)
            }
        }

    @Test
    fun `a template that needs fixing is not shared`() =
        runTest {
            val broken = userTemplate.copy(content = userTemplate.content + " {{ pasword }}")
            coEvery { mockStore.getUserTemplates() } returns listOf(broken)

            vm.events.test {
                vm.shareAsFile(listOf(broken.id))
                assertEquals(broken, (awaitItem() as TemplateListEvent.ShareBlocked).template)
                vm.textToColleague(broken.id)
                assertEquals(broken, (awaitItem() as TemplateListEvent.ShareBlocked).template)
            }
        }

    @Test
    fun `setActiveTemplate emits blocked event for invalid template`() =
        runTest {
            val invalidTemplate = userTemplate.copy(content = "Missing variables")
            coEvery { mockStore.setActiveTemplate(invalidTemplate.id) } returns
                TemplateSelectionResult.Blocked(
                    invalidTemplate,
                    TemplateProblems(missing = listOf("{{ customer_name }}", "{{ ssid }}")),
                )

            vm.events.test {
                vm.setActiveTemplate(invalidTemplate.id)
                advanceUntilIdle()

                val event = awaitItem()
                assertTrue(event is TemplateListEvent.TemplateSelectionBlocked)
                assertEquals(invalidTemplate, (event as TemplateListEvent.TemplateSelectionBlocked).template)
            }
        }

    @Test
    fun `undoTemplateSelection delegates token without emitting another selection event`() =
        runTest {
            val change =
                TemplateSelectionChange(
                    selectedTemplateId = userTemplate.id,
                    selectedLastUsedAt = 200L,
                    previousActiveTemplateId = DEFAULT_TEMPLATE_ID,
                    previousSelectedLastUsedAt = 50L,
                )
            coEvery { mockStore.undoTemplateSelection(change) } returns true

            vm.events.test {
                vm.undoTemplateSelection(change)
                advanceUntilIdle()

                coVerify { mockStore.undoTemplateSelection(change) }
                expectNoEvents()
            }
        }

    @Test
    fun `renameTemplate preserves content and tags and emits renamed event`() =
        runTest {
            coEvery { mockStore.getTemplate(userTemplate.id) } returns userTemplate.copy(tags = listOf("Install"))

            vm.events.test {
                vm.renameTemplate(userTemplate.id, "  Priority Install  ")
                advanceUntilIdle()

                coVerify {
                    mockStore.saveTemplate(
                        match {
                            it.name == "Priority Install" &&
                                it.content == userTemplate.content &&
                                it.tags == listOf("Install")
                        },
                    )
                }
                val event = awaitItem()
                assertTrue(event is TemplateListEvent.TemplateRenamed)
            }
        }

    @Test
    fun `filterAndOrderTemplates uses OR semantics for multiple case-insensitive tags`() {
        val install = userTemplate.copy(id = "install", tags = listOf("Install"))
        val repair = userTemplate.copy(id = "repair", tags = listOf("REPAIR"))
        val unrelated = userTemplate.copy(id = "business", tags = listOf("Business"))

        val result =
            filterAndOrderTemplates(
                templates = listOf(defaultTemplate, install, repair, unrelated),
                activeTemplateId = DEFAULT_TEMPLATE_ID,
                searchQuery = "",
                selectedTags = setOf("install", "Repair"),
            )

        assertEquals(listOf(install, repair), result)
    }

    @Test
    fun `filterAndOrderTemplates requires both query and tag filters to match`() {
        val englishInstall =
            userTemplate.copy(
                id = "english-install",
                name = "English Install",
                tags = listOf("Install"),
            )
        val spanishInstall =
            userTemplate.copy(
                id = "spanish-install",
                name = "Spanish Install",
                tags = listOf("Install"),
            )
        val englishRepair =
            userTemplate.copy(
                id = "english-repair",
                name = "English Repair",
                tags = listOf("Repair"),
            )

        val result =
            filterAndOrderTemplates(
                templates = listOf(englishInstall, spanishInstall, englishRepair),
                activeTemplateId = englishRepair.id,
                searchQuery = "English",
                selectedTags = setOf("Install"),
            )

        assertEquals(listOf(englishInstall), result)
    }
}
