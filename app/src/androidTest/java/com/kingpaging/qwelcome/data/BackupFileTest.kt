package com.kingpaging.qwelcome.data

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kingpaging.qwelcome.QWelcomeApplication
import com.kingpaging.qwelcome.testutil.ImportFixtureProvider
import com.kingpaging.qwelcome.viewmodel.export.ExportEvent
import com.kingpaging.qwelcome.viewmodel.export.ExportType
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Saves through Android's real file access, because a stand-in cannot show what is left in a file. */
@RunWith(AndroidJUnit4::class)
class BackupFileTest {
    private val application = ApplicationProvider.getApplicationContext<QWelcomeApplication>()
    private val settingsStore = application.appContainer.settingsStore
    private val repository = application.appContainer.importExportRepository
    private val file = File(application.cacheDir, "backup-file-test.json")
    private val templates =
        List(5) { number ->
            Template(
                id = "backup-file-test-$number",
                name = "Visit $number",
                content = "Hello {{ customer_name }}, your network is {{ ssid }}.",
            )
        }

    @Before
    fun setUp() = runBlocking { settingsStore.saveTemplates(templates) }

    @After
    fun tearDown() =
        runBlocking {
            templates.forEach { settingsStore.deleteTemplate(it.id) }
            file.delete()
            Unit
        }

    @Test
    fun shortBackupSavedOverALongerOne_canBeImported() =
        runBlocking {
            assertEquals(ExportEvent.FileSaved(ExportType.FULL_BACKUP), saveFullBackup(Uri.fromFile(file)))
            val longerSize = file.length()
            templates.drop(1).forEach { settingsStore.deleteTemplate(it.id) }

            assertEquals(ExportEvent.FileSaved(ExportType.FULL_BACKUP), saveFullBackup(Uri.fromFile(file)))

            val result = repository.validateImport(file.readText())
            assertTrue("$result", result is ImportValidationResult.ValidFullBackup)
            val ids = (result as ImportValidationResult.ValidFullBackup).backup.templates.map { it.id }
            assertEquals(listOf(templates.first().id), ids.filter { it.startsWith("backup-file-test") })
            assertTrue(file.length() < longerSize)
        }

    @Test
    fun storageAppThatRefusesToWrite_isReportedAsNotSaved() =
        runBlocking {
            val readOnlyFile = ImportFixtureProvider.contentUri(InstrumentationRegistry.getInstrumentation().context)

            assertEquals(ExportEvent.FileSaveFailed, saveFullBackup(readOnlyFile))
        }

    private suspend fun saveFullBackup(uri: Uri): ExportEvent {
        val viewModel = ExportViewModel(repository, settingsStore, contentResolver = application.contentResolver)
        viewModel.exportFullBackup()
        return withTimeout(5_000) {
            viewModel.uiState.first { it.lastExportedJson != null }
            viewModel.onSaveToFileRequested().join()
            viewModel.savePendingFileExport(uri)
            viewModel.events.first { it is ExportEvent.FileSaved || it is ExportEvent.FileSaveFailed }
        }
    }
}
