package com.kingpaging.qwelcome.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import androidx.datastore.dataStoreFile
import com.google.protobuf.InvalidProtocolBufferException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val SETTINGS_FILE_NAME = "user_preferences.pb"
private const val DAMAGED_SETTINGS_FILE_NAME = "user_preferences.damaged.pb"

val Context.protoDataStore: DataStore<UserPreferences> by dataStore(
    fileName = SETTINGS_FILE_NAME,
    serializer = UserPreferencesSerializer,
)

/**
 * Puts default settings in the place of a file with damaged content, which stays beside them under another
 * name. Nobody can tell whether screen capture protection was on, and it must not go off unnoticed, so it
 * is on afterwards. Only for a file that [protoDataStore] could not read: it remembers nothing then and
 * reads again on the next try.
 */
internal suspend fun replaceDamagedSettings(context: Context) {
    val settingsFile = context.dataStoreFile(SETTINGS_FILE_NAME)
    val newFile = File("${settingsFile.path}.new")
    val newSettings =
        UserPreferences
            .newBuilder()
            .setPrivacySettings(PrivacySettings(screenCaptureProtectionEnabled = true).toProto())
            .build()

    // A missing settings file counts as default settings, with protection off. So the damaged file stays in
    // place, and the app asks again, until the complete new file replaces it in one step.
    newFile.outputStream().use { output ->
        UserPreferencesSerializer.writeTo(newSettings, output)
        output.fd.sync()
    }
    Files.copy(
        settingsFile.toPath(),
        settingsFile.resolveSibling(DAMAGED_SETTINGS_FILE_NAME).toPath(),
        StandardCopyOption.REPLACE_EXISTING,
    )
    Files.move(newFile.toPath(), settingsFile.toPath(), StandardCopyOption.ATOMIC_MOVE)
}

object UserPreferencesSerializer : Serializer<UserPreferences> {
    override val defaultValue: UserPreferences = UserPreferences.getDefaultInstance()

    override suspend fun readFrom(input: InputStream): UserPreferences {
        // Read before parsing: parseFrom(input) would report a failed read as damaged content, too.
        val content = input.readBytes()
        try {
            return UserPreferences.parseFrom(content)
        } catch (exception: InvalidProtocolBufferException) {
            throw CorruptionException("Cannot read proto.", exception)
        }
    }

    override suspend fun writeTo(
        t: UserPreferences,
        output: OutputStream,
    ) {
        t.writeTo(output)
        // DataStore 1.3.0 syncs the file before it empties its own buffer into it, so a power cut right after
        // saving could leave only zeros of all settings (https://issuetracker.google.com/issues/346197747).
        output.flush()
    }
}
