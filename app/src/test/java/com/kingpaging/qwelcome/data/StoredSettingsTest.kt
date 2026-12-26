package com.kingpaging.qwelcome.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

private const val HOME_ID = "0b6f7c52-8d1e-4c3a-9f27-5a1d3e8b4c60"
private const val SHOP_ID = "c94e2a17-3b5d-4f80-8e6c-7d2f1a0b9e35"

/**
 * Opens settings files of released versions. The app finds such a file after every update, and nobody can
 * go back to the old version, so each value has to come out where it was put in.
 *
 * The two files in test/resources/settings were made on 25 December 2026 with made-up data. For each one,
 * protoc generated the classes from user_preferences.proto at the tag of that version (v2.7.3 with protobuf
 * 4.34.1, v2.8.0 with 4.36.2). A builder of these classes set every field the version has, and writeTo()
 * saved it, as the serializer of both versions does. No two fields that could be mixed up hold the same
 * value.
 *
 * Never make a file again to turn a red test green: the files on the phones stay as they are.
 */
class StoredSettingsTest {
    @Test
    fun `settings saved by 2-7-3 open with every value in its place`() =
        runTest {
            val settings = UserPreferencesSerializer.readFrom(storedSettings("2.7.3").inputStream())

            assertValuesKnownTo273(settings)
            assertEquals(PrivacySettings(), PrivacySettings.fromProto(settings.privacySettings))
            assertTrue(settings.templateLastUsedEpochMillisMap.isEmpty())
        }

    @Test
    fun `settings saved by 2-8-0 open with every value in its place`() =
        runTest {
            val settings = UserPreferencesSerializer.readFrom(storedSettings("2.8.0").inputStream())

            assertValuesKnownTo273(settings)
            // Crash reporting was saved as "off", which is not the same as never saved. If both switches
            // were on, nobody would notice that their numbers were swapped.
            assertTrue(settings.privacySettings.hasCrashReportingEnabled())
            assertEquals(
                PrivacySettings(crashReportingEnabled = false, screenCaptureProtectionEnabled = true),
                PrivacySettings.fromProto(settings.privacySettings),
            )
            assertEquals(
                mapOf(HOME_ID to 1_786_635_000_000L, SHOP_ID to 1_786_701_600_000L),
                settings.templateLastUsedEpochMillisMap,
            )
        }

    /** Up to 2.9.0 the app kept a list of the apps used for sharing. Its number is reserved now. */
    @Test
    fun `a file with the old list of share apps opens and can be saved again`() =
        runTest {
            val stored = storedSettings("2.8.0")
            assertTrue("com.example.messages" in stored.decodeToString())

            val changed =
                UserPreferencesSerializer
                    .readFrom(stored.inputStream())
                    .toBuilder()
                    .setActiveTemplateId(HOME_ID)
                    .build()
            val saved = ByteArrayOutputStream().also { UserPreferencesSerializer.writeTo(changed, it) }.toByteArray()
            val reopened = UserPreferencesSerializer.readFrom(saved.inputStream())

            assertEquals(changed, reopened)
            assertValuesKnownTo273(reopened.toBuilder().setActiveTemplateId(SHOP_ID).build())
        }

    private fun assertValuesKnownTo273(settings: UserPreferences) {
        assertEquals(SHOP_ID, settings.activeTemplateId)
        assertEquals(
            TechProfile(name = "Sam Lee", title = "Field technician", dept = "Example Fiber"),
            TechProfile.fromProto(settings.techProfile),
        )
        assertEquals(
            listOf(
                Template(
                    id = HOME_ID,
                    name = "Home install",
                    content =
                        "Hi {{ customer_name }}, your Wi-Fi is ready 📶\nNetwork: {{ ssid }}\n" +
                            "Password: {{ password }}\n{{ tech_signature }}",
                    createdAt = "2026-06-02T14:05:31.204Z",
                    modifiedAt = "2026-07-19T09:41:07.880Z",
                    slug = "home_install",
                    sortOrder = 4,
                    tags = listOf("fiber", "home"),
                ),
                Template(
                    id = SHOP_ID,
                    name = "Shop install",
                    content = "Hello {{ customer_name }}, {{ ssid }} is your new network.",
                    createdAt = "2026-06-11T08:30:00Z",
                    modifiedAt = "2026-06-12T16:20:45.019Z",
                    slug = "shop_install",
                    sortOrder = 9,
                    tags = listOf("business"),
                ),
            ),
            settings.templatesList.map { Template.fromProto(it) },
        )
    }
}

/** The settings file that a released version saved, see [StoredSettingsTest]. */
internal fun storedSettings(version: String): ByteArray =
    checkNotNull(StoredSettingsTest::class.java.getResourceAsStream("/settings/user_preferences-$version.pb"))
        .use { it.readBytes() }
