package com.kingpaging.qwelcome.data

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.InputStream

class UserPreferencesSerializerTest {
    private val healthyFile = storedSettings("2.8.0")

    @Test
    fun `damaged content is reported as damaged`() =
        runTest {
            val zerosAfterPowerLoss = ByteArray(900)
            val secondHalfLost = healthyFile.copyOf().apply { fill(0, fromIndex = size / 2) }

            assertTrue(readError(zerosAfterPowerLoss.inputStream()) is CorruptionException)
            assertTrue(readError(secondHalfLost.inputStream()) is CorruptionException)
        }

    private suspend fun readError(input: InputStream): IOException? =
        try {
            UserPreferencesSerializer.readFrom(input)
            null
        } catch (exception: IOException) {
            exception
        }
}
