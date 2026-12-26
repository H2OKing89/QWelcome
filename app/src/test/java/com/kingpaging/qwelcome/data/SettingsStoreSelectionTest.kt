package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.fakeSettingsContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.ClassRule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreSelectionTest {
    private lateinit var store: SettingsStore
    private val firstTemplate = validTemplate("first")
    private val secondTemplate = validTemplate("second")

    @Before
    fun setup() =
        runBlocking {
            context.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
            store = SettingsStore(context, currentTimeMillis = { 100L })
            store.saveTemplates(listOf(firstTemplate, secondTemplate))
        }

    @After
    fun tearDown() =
        runBlocking {
            context.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
            Unit
        }

    @Test
    fun defaultPreferences_haveEmptyUsageHistory() =
        runBlocking {
            assertTrue(store.templateLastUsedFlow.first().isEmpty())
        }

    @Test
    fun aRestoreWritesNothing_whenAnythingOnTheReviewPageHasChanged() =
        runBlocking {
            val repository = ImportExportRepository(store, FakeResourceProvider())
            val incoming = firstTemplate.copy(content = secondTemplate.content + " from the backup")
            // The file selects a template that it does not bring along.
            val backup = FullBackup.create(TechProfile(name = "Pat Sample"), listOf(incoming), secondTemplate.id)
            val changes =
                listOf<suspend () -> Unit>(
                    { store.saveTemplate(firstTemplate.copy(name = "Edited meanwhile")) },
                    { store.saveTemplate(secondTemplate.copy(name = "Renamed meanwhile")) },
                    { store.saveTechProfile(TechProfile(name = "Edited meanwhile")) },
                )
            changes.forEach { change ->
                val review = repository.reviewBackup(backup)
                change()
                val before = store.getRestorableSettings()

                val result = repository.applyFullBackup(backup, importTechProfile = true, review = review)

                assertEquals(ImportApplyResult.ChangedMeanwhile, result)
                assertEquals(before, store.getRestorableSettings())
            }

            val review = repository.reviewBackup(backup)
            val result = repository.applyFullBackup(backup, importTechProfile = true, review = review)
            assertEquals(ImportApplyResult.Success(1, techProfileImported = true), result)
            assertTrue(incoming in store.getUserTemplates())
            assertEquals("Pat Sample", store.getTechProfile().name)
            assertEquals(review.nameInUseAfterwards, store.getActiveTemplate().name)
        }

    @Test
    fun forgetRecentShareApps_clearsOnlyTheOldList() =
        runBlocking {
            context.protoDataStore.updateData { it.toBuilder().addRecentSharePackages("com.example.mail").build() }

            store.forgetRecentShareApps()

            val settings = context.protoDataStore.data.first()
            assertEquals(0, settings.recentSharePackagesCount)
            assertEquals(2, settings.templatesCount)
        }

    @Test
    fun saveTemplate_replacesTheTemplateThatWasEdited() =
        runBlocking {
            val updatedFirst = firstTemplate.copy(name = "Updated First")

            store.saveTemplate(updatedFirst)

            assertEquals(listOf(secondTemplate, updatedFirst), store.getUserTemplates())
        }

    @Test
    fun saveTemplates_replacesMatchingIdAndAppendsNewTemplate() =
        runBlocking {
            val updatedFirst = firstTemplate.copy(name = "Updated First")
            val thirdTemplate = validTemplate("third")

            store.saveTemplates(listOf(updatedFirst, thirdTemplate))

            assertEquals(
                listOf(updatedFirst, secondTemplate, thirdTemplate),
                store.getUserTemplates(),
            )
        }

    @Test
    fun addSharedTemplates_changesNothingButTheTemplates() =
        runBlocking {
            store.saveTechProfile(TechProfile("Sam Lee", "Technician", "Example Fiber"))
            store.setActiveTemplate(firstTemplate.id)
            val before = context.protoDataStore.data.first()
            val shared =
                Template(
                    id = "dddddddd-0000-4000-8000-00000000000d",
                    name = "Shared",
                    content = "{{ customer_name }} {{ ssid }}",
                )

            store.addSharedTemplates(listOf(shared), replace = emptyMap())
            store.addSharedTemplates(listOf(shared), replace = emptyMap())

            val after = context.protoDataStore.data.first()
            assertEquals(before.templatesList, after.templatesList.dropLast(1))
            val stored = store.getUserTemplates().last()
            assertEquals(listOf(shared.id, "Shared", shared.content), listOf(stored.id, stored.name, stored.content))
            assertEquals(
                before,
                after
                    .toBuilder()
                    .clearTemplates()
                    .addAllTemplates(before.templatesList)
                    .build(),
            )
        }

    @Test
    fun addSharedTemplates_replacesOnlyTheTemplateThatWasShown() =
        runBlocking {
            store.setActiveTemplate(firstTemplate.id)
            val newer = firstTemplate.copy(content = firstTemplate.content + " Bye")

            store.addSharedTemplates(listOf(newer), replace = mapOf(newer.id to firstTemplate.copy(name = "Old page")))
            assertEquals(listOf(firstTemplate, secondTemplate), store.getUserTemplates().take(2))
            assertEquals(3, store.getUserTemplates().size)

            val newest = firstTemplate.copy(content = firstTemplate.content + " See you")
            store.addSharedTemplates(listOf(newest), replace = mapOf(newest.id to firstTemplate))
            assertEquals(3, store.getUserTemplates().size)
            assertEquals(newest.content, store.getActiveTemplate().content)
            assertEquals(firstTemplate.id, store.getActiveTemplateId())
        }

    @Test
    fun restoreFullBackup_replacesMatchingIdAndAppendsNewTemplate() =
        runBlocking {
            val updatedFirst = firstTemplate.copy(name = "Updated First")
            val thirdTemplate = validTemplate("third")

            store.restoreFullBackup(
                templates = listOf(updatedFirst, thirdTemplate),
                techProfile = null,
                activeTemplateId = null,
            )

            assertEquals(
                listOf(updatedFirst, secondTemplate, thirdTemplate),
                store.getUserTemplates(),
            )
        }

    @Test
    fun invalidTemplateIdentities_doNotMutateStoredTemplates() =
        runBlocking {
            val original = store.getUserTemplates()
            val invalidLists =
                listOf(
                    listOf(firstTemplate.copy(id = "")),
                    listOf(firstTemplate.copy(id = DEFAULT_TEMPLATE_ID)),
                    listOf(firstTemplate.copy(id = NEW_TEMPLATE_ID)),
                    listOf(firstTemplate, firstTemplate.copy(name = "Duplicate")),
                )

            invalidLists.forEach { templates ->
                try {
                    store.saveTemplates(templates)
                    org.junit.Assert.fail("Invalid templates must not be saved")
                } catch (_: IllegalArgumentException) {
                    assertEquals(original, store.getUserTemplates())
                }

                try {
                    store.restoreFullBackup(templates, techProfile = null, activeTemplateId = null)
                    org.junit.Assert.fail("Invalid templates must not be restored")
                } catch (_: IllegalArgumentException) {
                    assertEquals(original, store.getUserTemplates())
                }
            }
        }

    @Test
    fun selection_atomicallyUpdatesActiveIdAndUsageTimestamp() =
        runBlocking {
            val result = store.setActiveTemplate(firstTemplate.id)

            assertTrue(result is TemplateSelectionResult.Selected)
            assertEquals(firstTemplate.id, store.activeTemplateIdFlow.first())
            assertEquals(100L, store.templateLastUsedFlow.first()[firstTemplate.id])
        }

    @Test
    fun reselectingActiveTemplate_preservesUsageTimestamp() =
        runBlocking {
            store.setActiveTemplate(firstTemplate.id)
            val usageTimestamp = store.templateLastUsedFlow.first()[firstTemplate.id]

            val result = store.setActiveTemplate(firstTemplate.id)

            assertTrue(result is TemplateSelectionResult.AlreadyActive)
            assertEquals(usageTimestamp, store.templateLastUsedFlow.first()[firstTemplate.id])
        }

    @Test
    fun unknownSelection_doesNotMutateDefaultStateOrUsageHistory() =
        runBlocking {
            val result = store.setActiveTemplate("missing-template")

            assertTrue(result is TemplateSelectionResult.NotFound)
            assertEquals(DEFAULT_TEMPLATE_ID, store.activeTemplateIdFlow.first())
            assertTrue(store.templateLastUsedFlow.first().isEmpty())
        }

    @Test
    fun invalidSelection_doesNotMutateActiveIdOrUsageHistory() =
        runBlocking {
            val invalidTemplate =
                Template(
                    id = "invalid",
                    name = "Invalid",
                    content = "Missing required variables",
                )
            store.saveTemplate(invalidTemplate)

            val result = store.setActiveTemplate(invalidTemplate.id)

            assertTrue(result is TemplateSelectionResult.Blocked)
            assertEquals(DEFAULT_TEMPLATE_ID, store.activeTemplateIdFlow.first())
            assertTrue(store.templateLastUsedFlow.first().isEmpty())
        }

    @Test
    fun undo_restoresPreviousActiveIdAndTargetTimestamp() =
        runBlocking {
            store.setActiveTemplate(firstTemplate.id)
            store.setActiveTemplate(secondTemplate.id)
            val result = store.setActiveTemplate(firstTemplate.id)
            val change = (result as TemplateSelectionResult.Selected).change

            assertTrue(store.undoTemplateSelection(change))
            assertFalse(store.undoTemplateSelection(change))
            assertEquals(secondTemplate.id, store.activeTemplateIdFlow.first())
            assertEquals(100L, store.templateLastUsedFlow.first()[firstTemplate.id])
        }

    @Test
    fun undo_fallsBackToDefaultWhenPreviousTemplateWasDeleted() =
        runBlocking {
            store.setActiveTemplate(firstTemplate.id)
            val change =
                (
                    store.setActiveTemplate(secondTemplate.id) as TemplateSelectionResult.Selected
                ).change
            store.deleteTemplate(firstTemplate.id)

            assertTrue(store.undoTemplateSelection(change))
            assertEquals(DEFAULT_TEMPLATE_ID, store.activeTemplateIdFlow.first())
        }

    @Test
    fun undo_rejectsStaleTokenAfterRapidReselection() =
        runBlocking {
            val staleChange = (store.setActiveTemplate(firstTemplate.id) as TemplateSelectionResult.Selected).change
            store.setActiveTemplate(secondTemplate.id)
            store.setActiveTemplate(firstTemplate.id)

            assertFalse(store.undoTemplateSelection(staleChange))
            assertEquals(firstTemplate.id, store.activeTemplateIdFlow.first())
            assertEquals(102L, store.templateLastUsedFlow.first()[firstTemplate.id])
        }

    @Test
    fun deleteAndReset_pruneUsageHistory() =
        runBlocking {
            store.setActiveTemplate(firstTemplate.id)
            store.setActiveTemplate(secondTemplate.id)

            store.deleteTemplate(firstTemplate.id)
            assertNull(store.templateLastUsedFlow.first()[firstTemplate.id])

            store.resetToDefaultTemplate()
            assertTrue(store.templateLastUsedFlow.first().isEmpty())
        }

    @Test
    fun restore_doesNotRecordUsageAndFallsBackFromInvalidTemplate() =
        runBlocking {
            val invalidTemplate =
                Template(
                    id = "invalid",
                    name = "Invalid",
                    content = "Missing required variables",
                )
            store.saveTemplate(invalidTemplate)

            assertEquals(firstTemplate.id, store.restoreActiveTemplate(firstTemplate.id))
            assertTrue(store.templateLastUsedFlow.first().isEmpty())

            assertEquals(DEFAULT_TEMPLATE_ID, store.restoreActiveTemplate(invalidTemplate.id))
            assertEquals(DEFAULT_TEMPLATE_ID, store.activeTemplateIdFlow.first())
            assertTrue(store.templateLastUsedFlow.first().isEmpty())
        }

    private fun validTemplate(id: String) =
        Template(
            id = id,
            name = id.replaceFirstChar(Char::uppercase),
            content = "Hello {{ customer_name }}, use {{ ssid }}.",
        )

    companion object {
        // One folder for all tests here, because protoDataStore stays with the first folder it gets.
        @ClassRule
        @JvmField
        val folder = TemporaryFolder()

        private val context by lazy { fakeSettingsContext(folder.root) }
    }
}
