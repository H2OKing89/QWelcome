package com.kingpaging.qwelcome.data

import android.util.Log
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportExportRepositoryTest {
    private val settingsStore = mockk<SettingsStore>(relaxed = true)
    private val encodeDefaultsJson = Json { encodeDefaults = true }

    private val repository =
        ImportExportRepository(
            settingsStore = settingsStore,
            resourceProvider = FakeResourceProvider(),
        )

    @Test
    fun `validateImport returns invalid when payload exceeds hard limit by length`() =
        runTest {
            val oversized = "a".repeat(MAX_IMPORT_SIZE_BYTES + 1)

            val result = repository.validateImport(oversized)

            assertTrue(result is ImportValidationResult.Invalid)
            val message = (result as ImportValidationResult.Invalid).message
            assertTrue(message.startsWith("string_${R.string.error_import_too_large}["))
            assertTrue(message.contains(formatBytesAsMb(MAX_IMPORT_SIZE_BYTES.toLong())))
        }

    @Test
    fun `validateImport returns invalid when utf8 byte size exceeds hard limit`() =
        runTest {
            val oversizedUtf8 = "€".repeat(MAX_IMPORT_SIZE_BYTES / 2 + 1)

            val result = repository.validateImport(oversizedUtf8)

            assertTrue(result is ImportValidationResult.Invalid)
            val message = (result as ImportValidationResult.Invalid).message
            assertTrue(message.startsWith("string_${R.string.error_import_too_large}["))
            assertTrue(message.contains(formatBytesAsMb(MAX_IMPORT_SIZE_BYTES.toLong())))
        }

    @Test
    fun `customer message pasted into import is neither shown nor logged`() =
        runTest {
            val shortMessage = "Hi Jordan Example, network Example-Home-5G, password fiber-demo-2026."
            val longMessage = shortMessage + " Your account number is 000111.".repeat(10)
            val logged = mutableListOf<Throwable>()
            mockkStatic(Log::class)
            try {
                every { Log.e(any(), any(), capture(logged)) } returns 0

                listOf(shortMessage, longMessage).forEach { message ->
                    val result = repository.validateImport(message) as ImportValidationResult.Invalid

                    val shownAndLogged = result.message + logged.joinToString { it.stackTraceToString() }
                    listOf("Jordan", "Example-Home-5G", "fiber-demo-2026", "000111").forEach { detail ->
                        assertFalse("$detail in: $shownAndLogged", detail in shownAndLogged)
                    }
                }
            } finally {
                unmockkStatic(Log::class)
            }
        }

    @Test
    fun `exportTemplatePack returns localized no templates message when nothing to export`() =
        runTest {
            val result = repository.exportTemplatePack()

            assertTrue(result is ExportResult.Error)
            assertEquals(
                "string_${R.string.error_no_templates_to_export}",
                (result as ExportResult.Error).message,
            )
        }

    @Test
    fun `exportTemplatePack returns specific message when built in default is explicitly requested`() =
        runTest {
            coEvery { settingsStore.getAllTemplates() } returns
                listOf(
                    Template(
                        id = DEFAULT_TEMPLATE_ID,
                        name = "Default",
                        content = "Hello {{ customer_name }} {{ ssid }}",
                    ),
                )

            val result = repository.exportTemplatePack(listOf(DEFAULT_TEMPLATE_ID))

            assertTrue(result is ExportResult.Error)
            assertEquals(
                "string_${R.string.error_export_default_template_not_supported}",
                (result as ExportResult.Error).message,
            )
        }

    @Test
    fun `validateImport accepts full backup with only a tech profile`() =
        runTest {
            val backup =
                FullBackup.create(
                    techProfile = TechProfile(name = "Tech", title = "Field Tech", dept = "Dept"),
                    templates = emptyList(),
                    appVersion = "1.0.0",
                )
            val json = encodeDefaultsJson.encodeToString(backup)

            val result = repository.validateImport(json)

            assertTrue(result is ImportValidationResult.ValidFullBackup)
            assertEquals(backup, (result as ImportValidationResult.ValidFullBackup).backup)
        }

    @Test
    fun `legacy full backup with loadout keys validates and applies`() =
        runTest {
            coEvery { settingsStore.getUserTemplates() } returns emptyList()
            coEvery { settingsStore.getAllTemplates() } returns emptyList()

            val legacyJson =
                """
                {
                  "schemaVersion": 1,
                  "kind": "full-backup",
                  "exportedAt": "2026-02-10T08:00:00Z",
                  "appVersion": "2.4.0",
                  "techProfile": {
                    "name": "Tech",
                    "title": "Field Tech",
                    "dept": "Network Services"
                  },
                  "templates": [
                    {
                      "id": "template-1",
                      "name": "Install Welcome",
                      "content": "Hello {{ customer_name }}, SSID: {{ ssid }}",
                      "createdAt": "2026-02-01T00:00:00Z",
                      "modifiedAt": "2026-02-01T00:00:00Z",
                      "slug": "install-welcome",
                      "sortOrder": 1,
                      "tags": ["Install"]
                    }
                  ],
                  "loadouts": [
                    { "id": "loadout-1", "name": "Morning", "templateId": "template-1" }
                  ],
                  "activeLoadoutId": "loadout-1",
                  "defaults": { "defaultTemplateId": "template-1" }
                }
                """.trimIndent()

            val validation = repository.validateImport(legacyJson)
            assertTrue(validation is ImportValidationResult.ValidFullBackup)

            val backup = (validation as ImportValidationResult.ValidFullBackup).backup
            val applyResult = repository.applyFullBackup(backup)

            assertTrue(applyResult is ImportApplyResult.Success)
            coVerify {
                settingsStore.restoreFullBackup(
                    templates = backup.templates,
                    techProfile = null,
                    activeTemplateId = "template-1",
                )
            }
            coVerify(exactly = 0) { settingsStore.saveTemplates(any()) }
            coVerify(exactly = 0) { settingsStore.saveTechProfile(any()) }
            coVerify(exactly = 0) { settingsStore.restoreActiveTemplate(any()) }
            coVerify(exactly = 0) { settingsStore.setActiveTemplate(any()) }
        }

    @Test
    fun `full backup restore includes selected tech profile in atomic write`() =
        runTest {
            val profile = TechProfile(name = "Tech", title = "Field Tech", dept = "Network Services")
            val backup =
                FullBackup.create(
                    techProfile = profile,
                    templates =
                        listOf(
                            Template(
                                id = "template-1",
                                name = "Install Welcome",
                                content = "Hello {{ customer_name }}, SSID: {{ ssid }}",
                            ),
                        ),
                    appVersion = "2.7.3",
                )

            val result = repository.applyFullBackup(backup, importTechProfile = true)

            assertTrue(result is ImportApplyResult.Success)
            coVerify {
                settingsStore.restoreFullBackup(
                    templates = backup.templates,
                    techProfile = profile,
                    activeTemplateId = any(),
                )
            }
        }

    @Test
    fun `full backup restore leaves optional profile and active template unchanged`() =
        runTest {
            val backup =
                FullBackup.create(
                    techProfile = TechProfile(name = "Tech", title = "Field Tech", dept = "Network Services"),
                    templates =
                        listOf(
                            Template(
                                id = "template-1",
                                name = "Install Welcome",
                                content = "Hello {{ customer_name }}, SSID: {{ ssid }}",
                            ),
                        ),
                    appVersion = "2.7.3",
                )

            val result =
                repository.applyFullBackup(
                    backup = backup,
                    importTechProfile = false,
                    importDefaultTemplate = false,
                )

            assertTrue(result is ImportApplyResult.Success)
            coVerify {
                settingsStore.restoreFullBackup(
                    templates = backup.templates,
                    techProfile = null,
                    activeTemplateId = null,
                )
            }
        }
}
