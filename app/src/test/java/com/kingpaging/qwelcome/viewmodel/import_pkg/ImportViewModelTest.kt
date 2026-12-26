package com.kingpaging.qwelcome.viewmodel.import_pkg

import app.cash.turbine.test
import com.kingpaging.qwelcome.data.BackupReview
import com.kingpaging.qwelcome.data.ExportedTechProfile
import com.kingpaging.qwelcome.data.FullBackup
import com.kingpaging.qwelcome.data.ImportApplyResult
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.ImportValidationResult
import com.kingpaging.qwelcome.data.SharedRead
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mockRepo = mockk<ImportExportRepository>(relaxed = true)
    private lateinit var vm: ImportViewModel

    private val validResult =
        ImportValidationResult.ValidFullBackup(
            backup = FullBackup(techProfile = ExportedTechProfile(name = "Sam Lee"), templates = emptyList()),
            review = BackupReview(),
            warnings = emptyList(),
        )

    @Before
    fun setup() {
        coEvery { mockRepo.reviewBackup(any()) } returns BackupReview()
        vm = ImportViewModel(mockRepo, FakeResourceProvider())
    }

    @Test
    fun `initial state is Idle with no errors`() {
        assertEquals(ImportStep.Idle, vm.uiState.value.step)
        assertNull(vm.uiState.value.error)
        assertEquals(false, vm.uiState.value.isImporting)
    }

    @Test
    fun `new destination instance does not restore staged import`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns validResult
            vm.onJsonContentReceived("{}")
            advanceUntilIdle()
            assertTrue(vm.uiState.value.step is ImportStep.Validated)

            val restoredViewModel = ImportViewModel(mockRepo, FakeResourceProvider())

            assertEquals(ImportStep.Idle, restoredViewModel.uiState.value.step)
            assertNull(restoredViewModel.uiState.value.error)
            assertEquals(false, restoredViewModel.uiState.value.isImporting)
        }

    @Test
    fun `valid JSON transitions to Validated step`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns validResult

            vm.onJsonContentReceived("{}")
            advanceUntilIdle()

            val step = vm.uiState.value.step
            assertTrue(step is ImportStep.Validated)
            assertEquals(false, vm.uiState.value.isImporting)
        }

    @Test
    fun `shared templates go to their own page and are never applied here`() =
        runTest {
            val read = SharedRead.Templates(listOf(Template(name = "Welcome", content = "{{ customer_name }}")))
            coEvery { mockRepo.validateImport(any()) } returns ImportValidationResult.SharedTemplates(read)

            vm.onPasteContent("text")
            advanceUntilIdle()
            assertEquals(ImportStep.Shared(read), vm.uiState.value.step)
            vm.onImportConfirmed()
            advanceUntilIdle()

            coVerify(exactly = 0) { mockRepo.applyFullBackup(any(), any(), any(), any()) }
        }

    @Test
    fun `invalid JSON sets error and stays Idle`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns
                ImportValidationResult.Invalid("Invalid JSON format")

            vm.onJsonContentReceived("bad json")
            advanceUntilIdle()

            assertEquals(ImportStep.Idle, vm.uiState.value.step)
            assertEquals("Invalid JSON format", vm.uiState.value.error)
            assertEquals(ImportEvent.ImportRejected, vm.events.first())
        }

    @Test
    fun `confirm import transitions to Complete and emits success event`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns validResult
            coEvery { mockRepo.applyFullBackup(any(), any(), any(), any()) } returns
                ImportApplyResult.Success(templatesImported = 1, techProfileImported = false)

            vm.onJsonContentReceived("{}")
            advanceUntilIdle()

            vm.events.test {
                vm.onImportConfirmed()
                advanceUntilIdle()

                assertEquals(ImportStep.Complete(profileImported = false), vm.uiState.value.step)

                val event = awaitItem()
                assertTrue(event is ImportEvent.ImportSuccess)
                assertEquals(1, (event as ImportEvent.ImportSuccess).templatesImported)
                assertEquals(false, event.techProfileImported)
            }
        }

    @Test
    fun `confirmed full backup finishes as an import with a profile`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns
                ImportValidationResult.ValidFullBackup(
                    backup = FullBackup(techProfile = ExportedTechProfile(name = "Sam Lee"), templates = emptyList()),
                    review = BackupReview(),
                    warnings = emptyList(),
                )
            coEvery { mockRepo.applyFullBackup(any(), any(), any(), any()) } returns
                ImportApplyResult.Success(templatesImported = 0, techProfileImported = true)

            vm.onJsonContentReceived("{}")
            advanceUntilIdle()
            vm.onImportConfirmed()
            advanceUntilIdle()

            coVerify {
                mockRepo.applyFullBackup(
                    any(),
                    importTechProfile = true,
                    importDefaultTemplate = true,
                    review = any(),
                )
            }
            assertEquals(ImportStep.Complete(profileImported = true), vm.uiState.value.step)
        }

    @Test
    fun `a template changed meanwhile is shown again before anything is stored`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns validResult
            val changed = BackupReview(nameInUseAfterwards = "Other")
            coEvery { mockRepo.reviewBackup(any()) } returns changed
            coEvery { mockRepo.applyFullBackup(any(), any(), any(), validResult.review) } returns
                ImportApplyResult.ChangedMeanwhile
            coEvery { mockRepo.applyFullBackup(any(), any(), any(), changed) } returns
                ImportApplyResult.Success(1, true)
            vm.onJsonContentReceived("{}")
            advanceUntilIdle()

            vm.onImportConfirmed()
            advanceUntilIdle()

            assertEquals(ImportStep.Validated(validResult.copy(review = changed)), vm.uiState.value.step)
            assertEquals(false, vm.uiState.value.isImporting)

            vm.onImportConfirmed()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.step is ImportStep.Complete)
        }

    @Test
    fun `apply error resets to Idle and emits failure event`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns validResult
            coEvery { mockRepo.applyFullBackup(any(), any(), any(), any()) } returns
                ImportApplyResult.Error("Write failed")

            vm.onJsonContentReceived("{}")
            advanceUntilIdle()

            vm.events.test {
                vm.onImportConfirmed()
                advanceUntilIdle()

                assertEquals(ImportStep.Idle, vm.uiState.value.step)
                assertEquals("Write failed", vm.uiState.value.error)

                val event = awaitItem()
                assertTrue(event is ImportEvent.ImportFailed)
                assertEquals("Write failed", (event as ImportEvent.ImportFailed).message)
            }
        }

    @Test
    fun `reset cancels in-flight import and returns to Idle`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns validResult

            vm.onJsonContentReceived("{}")
            advanceUntilIdle()

            vm.reset()

            assertEquals(ImportStep.Idle, vm.uiState.value.step)
            assertNull(vm.uiState.value.error)
            assertEquals(false, vm.uiState.value.isImporting)
        }

    @Test
    fun `duplicate submit while importing is ignored`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns validResult

            // First call starts import
            vm.onJsonContentReceived("{}")
            // Second call while still importing should be ignored
            vm.onJsonContentReceived("{}")

            advanceUntilIdle()

            // Should only have processed once
            val step = vm.uiState.value.step
            assertTrue(step is ImportStep.Validated)
        }

    @Test
    fun `onPasteContent delegates to onJsonContentReceived`() =
        runTest {
            coEvery { mockRepo.validateImport(any()) } returns validResult

            vm.onPasteContent("{}")
            advanceUntilIdle()

            assertTrue(vm.uiState.value.step is ImportStep.Validated)
        }

    @Test
    fun `onOpenFileRequest emits RequestFileOpen event`() =
        runTest {
            vm.events.test {
                vm.onOpenFileRequest()
                advanceUntilIdle()

                val event = awaitItem()
                assertTrue(event is ImportEvent.RequestFileOpen)
            }
        }
}
