package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * One backup in the format of each older version, with made-up data. People keep such files for years.
 * Never regenerate a file to make a failing test pass: then a real backup would fail as well.
 */
class BackupFilesTest {
    private val store =
        mockk<SettingsStore>(relaxed = true) {
            coEvery { restoreFullBackup(any(), any(), any(), any()) } returns true
            coEvery { getRestorableSettings() } returns
                RestorableSettings(emptyList(), DEFAULT_TEMPLATE_ID, TechProfile())
        }
    private val resources = FakeResourceProvider()

    private val install =
        Template(
            id = "d290f1ee-6c54-4b01-90e6-d701748f0851",
            name = "Residential install",
            content =
                "Hi {{ customer_name }} 🎉\n\nWi-Fi: {{ ssid }}\nPassword: {{ password }}\n\n{{ tech_signature }}",
            createdAt = "2026-01-20T08:00:00Z",
            modifiedAt = "2026-01-25T10:00:00Z",
            slug = "residential_install",
            sortOrder = 3,
            tags = listOf("Install", "Fiber"),
        )
    private val repair =
        Template(
            id = "7c9e6679-7425-40de-944b-e07fc1f90ae7",
            name = "Repair visit",
            content = "Hello {{customer_name}}, \"{{ ssid }}\" is back. Account {{ account_number }}",
            createdAt = "2026-02-01T00:00:00Z",
            modifiedAt = "2026-02-01T00:00:00Z",
            slug = "repair_visit",
        )
    private val profile = TechProfile(name = "Pat Sample", title = "Field Technician", dept = "Example Fiber")

    @Test
    fun `backups of every older version come back whole`() =
        runTest {
            val newest = install.copy(modifiedAt = "2026-12-20T10:00:00Z")
            mapOf(
                "2.2.0" to (listOf(install.copy(sortOrder = 0, tags = emptyList())) to install.id),
                "2.3.0" to (listOf(install, repair) to repair.id),
                "2.8.0" to (listOf(newest, repair) to repair.id),
                "2.10.0" to (listOf(newest, repair) to repair.id),
            ).forEach { (version, expected) ->
                val (templates, inUseId) = expected
                val result = repository().validateImport(backup(version)) as ImportValidationResult.ValidFullBackup
                assertEquals(version, templates, result.backup.templates)
                assertEquals(version, emptyList<ImportWarning>(), result.warnings)

                repository().applyFullBackup(result.backup, importTechProfile = true)
                coVerify { store.restoreFullBackup(templates, profile, inUseId, any()) }
            }
        }

    @Test
    fun `a new backup has the format of the stored file`() =
        runTest {
            coEvery { store.getTechProfile() } returns profile
            coEvery { store.getAllTemplates() } returns
                listOf(install.copy(modifiedAt = "2026-12-20T10:00:00Z"), repair)
            coEvery { store.getActiveTemplateId() } returns repair.id

            val exported = (repository().exportFullBackup() as ExportResult.Success).json

            assertEquals(backup("2.10.0").withoutDateAndVersion(), exported.withoutDateAndVersion())
        }

    @Test
    fun `a wrong or damaged file is explained without computer words`() =
        runTest {
            val whole = backup("2.8.0")
            val damaged = resources.getString(R.string.error_import_damaged)
            val nothing = resources.getString(R.string.error_import_nothing_found)
            val newer = resources.getString(R.string.error_import_newer)
            mapOf(
                "cut in half" to (whole.take(whole.length / 2) to damaged),
                // A longer file was overwritten by a shorter one, see IMX-01.
                "old ending" to (whole + whole.takeLast(200) to damaged),
                "a field missing" to (whole.replace("\"techProfile\"", "\"profile\"") to damaged),
                "same ID twice" to (whole.replace(repair.id, install.id) to damaged),
                "newer and unreadable" to
                    (
                        whole
                            .replace(
                                "\"schemaVersion\": 1",
                                "\"schemaVersion\": 9",
                            ).replace("\"templates\"", "\"t\"") to
                            newer
                    ),
                "shopping list" to ("Milk and bread" to nothing),
                "nothing" to ("  " to resources.getString(R.string.error_import_empty_input)),
            ).forEach { (kind, file) ->
                val (text, message) = file
                assertEquals(kind, ImportValidationResult.Invalid(message), repository().validateImport(text))
            }
        }

    @Test
    fun `an invisible mark at the start does no harm`() =
        runTest {
            val marked = "\uFEFF" + backup("2.8.0")
            assertTrue(repository().validateImport(marked) is ImportValidationResult.ValidFullBackup)
        }

    private fun TestScope.repository() = ImportExportRepository(store, resources, StandardTestDispatcher(testScheduler))

    private fun backup(version: String) = File("src/test/resources/backups/full-backup-$version.json").readText()

    private fun String.withoutDateAndVersion() = replace(Regex("\"(exportedAt|appVersion)\": \".*?\""), "\"$1\": \"\"")
}
