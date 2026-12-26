package com.kingpaging.qwelcome.viewmodel.templates

import app.cash.turbine.test
import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.SharedOutcome
import com.kingpaging.qwelcome.data.SharedRead
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateText
import com.kingpaging.qwelcome.data.planSharedTemplates
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AddTemplatesViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(dispatcher)

    private val builtIn = Template(DEFAULT_TEMPLATE_ID, "Default", "Welcome {{ customer_name }}, {{ ssid }}")
    private val mine = Template(MINE_ID, "Repair visit", "Hi {{ customer_name }}, {{ ssid }} works again.")
    private val newer = mine.copy(content = mine.content + " Bye")
    private val store = mockk<SettingsStore>()
    private lateinit var vm: AddTemplatesViewModel

    @Before
    fun setup() {
        val all = listOf(builtIn, mine)
        coEvery { store.getAllTemplates() } returns all
        coEvery { store.getActiveTemplateId() } returns MINE_ID
        coEvery { store.getActiveTemplate() } returns mine
        coEvery { store.addSharedTemplates(any(), any()) } answers {
            planSharedTemplates(firstArg(), all, MINE_ID, secondArg())
        }
        vm = AddTemplatesViewModel(ImportExportRepository(store, FakeResourceProvider(), dispatcher))
    }

    private fun review() = vm.uiState.value as AddTemplatesUiState.Review

    private fun changed() = review().outcomes.single() as SharedOutcome.Changed

    @Test
    fun `a changed template is kept beside mine unless Replace is chosen`() =
        runTest {
            vm.load { TemplateText.write(newer) }
            advanceUntilIdle()
            assertTrue(changed().canReplace && !changed().replacesMine)
            assertEquals(MINE_ID, review().inUseId)
            coVerify(exactly = 0) { store.addSharedTemplates(any(), any()) }

            vm.chooseReplace(changed(), isReplacing = true)
            advanceUntilIdle()
            assertTrue(changed().replacesMine)

            vm.chooseReplace(changed(), isReplacing = false)
            advanceUntilIdle()
            assertFalse(changed().replacesMine)
        }

    @Test
    fun `two quick taps on Add store once`() =
        runTest {
            vm.load { TemplateText.write(newer) }
            advanceUntilIdle()

            vm.confirm()
            vm.confirm()
            advanceUntilIdle()
            vm.confirm()
            advanceUntilIdle()

            coVerify(exactly = 1) { store.addSharedTemplates(any(), any()) }
            assertEquals(mine, (vm.uiState.value as AddTemplatesUiState.Added).inUse)
        }

    @Test
    fun `Add waits until the page shows the last choice`() =
        runTest {
            vm.load { TemplateText.write(newer) }
            advanceUntilIdle()
            val planned = CompletableDeferred<Unit>()
            coEvery { store.getAllTemplates() } coAnswers {
                planned.await()
                listOf(builtIn, mine)
            }

            vm.chooseReplace(changed(), isReplacing = false)
            vm.chooseReplace(changed(), isReplacing = true)
            vm.confirm()
            coVerify(exactly = 0) { store.addSharedTemplates(any(), any()) }
            planned.complete(Unit)
            advanceUntilIdle()

            assertTrue(changed().replacesMine && !review().isPlanning)
            vm.confirm()
            advanceUntilIdle()
            coVerify(exactly = 1) { store.addSharedTemplates(any(), any()) }
        }

    @Test
    fun `turning the phone keeps the choice of an import`() =
        runTest {
            val read = SharedRead.Templates(listOf(newer))
            vm.show(read)
            advanceUntilIdle()
            vm.chooseReplace(changed(), isReplacing = true)
            advanceUntilIdle()

            vm.show(read)
            advanceUntilIdle()
            assertTrue(changed().replacesMine)

            vm.show(read.copy())
            advanceUntilIdle()
            assertFalse(changed().replacesMine)
        }

    @Test
    fun `when storing fails the page and the choice stay`() =
        runTest {
            coEvery { store.addSharedTemplates(any(), any()) } throws IOException("disk full")
            vm.load { TemplateText.write(newer) }
            advanceUntilIdle()
            vm.chooseReplace(changed(), isReplacing = true)
            advanceUntilIdle()

            vm.confirm()
            advanceUntilIdle()

            assertTrue(review().saveFailed && !review().isSaving)
            assertTrue(changed().replacesMine)
        }

    @Test
    fun `every try has one result, also when it fails twice in the same way`() =
        runTest {
            vm.results.test {
                repeat(2) {
                    vm.load { null }
                    assertFalse(awaitItem())
                }
                vm.load { TemplateText.write(newer) }
                advanceUntilIdle()
                expectNoEvents()

                coEvery { store.addSharedTemplates(any(), any()) } throws IOException()
                repeat(2) {
                    vm.confirm()
                    assertFalse(awaitItem())
                }
                coEvery { store.addSharedTemplates(any(), any()) } returns emptyList()
                vm.confirm()
                assertTrue(awaitItem())
            }
        }

    @Test
    fun `every reason for not adding has its own page`() =
        runTest {
            val cases =
                listOf<Pair<suspend () -> String?, AddTemplatesUiState>>(
                    suspend { "Hi Jordan Example, network Example-Home-5G" } to AddTemplatesUiState.Unusable.NOT_FOUND,
                    suspend { "{\"schemaVersion\": 1" } to AddTemplatesUiState.Unusable.DAMAGED,
                    suspend { "{\"schemaVersion\": 9, \"kind\": \"new\"}" } to AddTemplatesUiState.Unusable.NEWER,
                    suspend { null } to AddTemplatesUiState.Unusable.UNREADABLE,
                    suspend { throw SharedTextTooBigException() } to AddTemplatesUiState.Unusable.TOO_BIG,
                    suspend { throw IllegalStateException("another app's fault") } to
                        AddTemplatesUiState.Unusable.UNREADABLE,
                )
            for ((read, expected) in cases) {
                vm.load(read)
                advanceUntilIdle()
                assertEquals(expected, vm.uiState.value)
            }
        }

    private companion object {
        const val MINE_ID = "aaaaaaaa-0000-4000-8000-00000000000a"
    }
}
