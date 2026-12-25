package com.kingpaging.qwelcome.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import com.google.protobuf.InvalidProtocolBufferException
import java.io.InputStream
import java.io.OutputStream

val Context.protoDataStore: DataStore<UserPreferences> by dataStore(
    fileName = "user_preferences.pb",
    serializer = UserPreferencesSerializer,
)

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
