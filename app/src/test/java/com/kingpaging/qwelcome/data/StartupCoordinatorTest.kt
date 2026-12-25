package com.kingpaging.qwelcome.data

import android.content.Context
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import com.kingpaging.qwelcome.testutil.fakeSettingsContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream
import java.nio.file.StandardWatchEventKinds.ENTRY_CREATE
import java.nio.file.StandardWatchEventKinds.ENTRY_DELETE
import java.nio.file.WatchEvent
import java.nio.file.WatchService
import java.util.concurrent.TimeUnit

/** Starts with real files, through the real serializer and the kind of store the app uses. */
class StartupCoordinatorTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var readingBreaksOff = false
    private val serializer =
        object : Serializer<UserPreferences> by UserPreferencesSerializer {
            override suspend fun readFrom(input: InputStream) =
                UserPreferencesSerializer.readFrom(if (readingBreaksOff) input.breakingOff() else input)
        }
    private val Context.settings by dataStore("user_preferences.pb", serializer)

    private val context by lazy { fakeSettingsContext(folder.root) }
    private val settingsFile by lazy { File(folder.root, "datastore/user_preferences.pb") }
    private val damagedFile by lazy { File(folder.root, "datastore/user_preferences.damaged.pb") }
    private val zerosAfterPowerLoss = ByteArray(900)

    @Test
    fun `after a damaged file the app starts with default settings and keeps the file`() =
        runTest {
            save(zerosAfterPowerLoss)
            val coordinator = coordinator()

            coordinator.retry()
            assertEquals(AppStartupState.Failed(settingsDamaged = true), coordinator.result())
            assertArrayEquals("Trying again changes nothing", zerosAfterPowerLoss, settingsFile.readBytes())

            coordinator.startWithDefaultSettings()
            assertEquals(AppStartupState.Ready, coordinator.result())
            assertArrayEquals(zerosAfterPowerLoss, damagedFile.readBytes())
            val settings = context.settings.data.first()
            assertTrue(settings.templatesList.isEmpty())
            assertEquals(
                PrivacySettings(crashReportingEnabled = false, screenCaptureProtectionEnabled = true),
                PrivacySettings.fromProto(settings.privacySettings),
            )

            val profile = TechProfile(name = "Sam Lee")
            context.settings.updateData { it.toBuilder().setTechProfile(profile.toProto()).build() }
            val saved = UserPreferences.parseFrom(settingsFile.readBytes())
            assertEquals(profile, TechProfile.fromProto(saved.techProfile))
            assertTrue(saved.privacySettings.screenCaptureProtectionEnabled)
        }

    @Test
    fun `a healthy file that could not be read stays where it is and opens later`() =
        runTest {
            val healthyFile = storedSettings("2.8.0")
            save(healthyFile)
            readingBreaksOff = true
            val coordinator = coordinator()

            coordinator.retry()
            assertEquals(AppStartupState.Failed(settingsDamaged = false), coordinator.result())
            coordinator.startWithDefaultSettings()
            assertEquals(AppStartupState.Failed(settingsDamaged = false), coordinator.result())
            assertArrayEquals(healthyFile, settingsFile.readBytes())
            assertFalse(damagedFile.exists())

            readingBreaksOff = false
            coordinator.retry()
            assertEquals(AppStartupState.Ready, coordinator.result())
            assertEquals(UserPreferences.parseFrom(healthyFile), context.settings.data.first())
        }

    @Test
    fun `an empty file holds default settings and is not damaged`() =
        runTest {
            save(ByteArray(0))
            val coordinator = coordinator()

            coordinator.retry()

            assertEquals(AppStartupState.Ready, coordinator.result())
            assertEquals(UserPreferences.getDefaultInstance(), context.settings.data.first())
        }

    @Test
    fun `when the new settings cannot be saved, the damaged file stays and the app asks again`() =
        runTest {
            save(zerosAfterPowerLoss)
            val blocker = File(folder.root, "datastore/user_preferences.pb.new").apply { mkdirs() }
            val coordinator = coordinator()
            coordinator.retry()
            coordinator.result()

            coordinator.startWithDefaultSettings()
            assertTrue(coordinator.result() is AppStartupState.Failed)
            assertArrayEquals(zerosAfterPowerLoss, settingsFile.readBytes())
            coordinator.retry()
            assertEquals(AppStartupState.Failed(settingsDamaged = true), coordinator.result())

            blocker.delete()
            coordinator.startWithDefaultSettings()
            assertEquals(AppStartupState.Ready, coordinator.result())
        }

    @Test
    fun `there is a settings file at every moment while a damaged one is replaced`() =
        runTest {
            // A missing file counts as default settings, with screen capture protection off.
            save(zerosAfterPowerLoss)
            val directory = checkNotNull(settingsFile.parentFile).toPath()

            directory.fileSystem.newWatchService().use { changes ->
                directory.register(changes, ENTRY_CREATE, ENTRY_DELETE)
                replaceDamagedSettings(context)
                assertEquals(ENTRY_CREATE, changes.firstChangeOf(settingsFile))
            }
        }

    private fun WatchService.firstChangeOf(file: File): WatchEvent.Kind<*>? {
        while (true) {
            val key = poll(20, TimeUnit.SECONDS) ?: return null
            key.pollEvents().firstOrNull { it.context().toString() == file.name }?.let { return it.kind() }
            key.reset()
        }
    }

    private fun TestScope.coordinator() =
        StartupCoordinator(
            scope = backgroundScope,
            initialize = { context.settings.data.first() },
            replaceDamagedSettings = { replaceDamagedSettings(context) },
        )

    private suspend fun StartupCoordinator.result() = state.first { it != AppStartupState.Loading }

    private fun save(content: ByteArray) {
        checkNotNull(settingsFile.parentFile).mkdirs()
        settingsFile.writeBytes(content)
    }

    private fun InputStream.breakingOff(): InputStream {
        val firstPart = ByteArray(300).also { DataInputStream(this).readFully(it) }
        val broken =
            object : InputStream() {
                override fun read(): Int = throw IOException("read failed")
            }
        return SequenceInputStream(firstPart.inputStream(), broken)
    }
}
