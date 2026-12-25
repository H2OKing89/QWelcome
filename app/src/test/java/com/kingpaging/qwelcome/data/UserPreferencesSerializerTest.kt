package com.kingpaging.qwelcome.data

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class UserPreferencesSerializerTest {
    private val healthyFile = storedSettings("2.8.0")

    @Test
    fun `saving ends with a flush, so nothing is left behind when the old file is replaced`() =
        runTest {
            val calls = mutableListOf<String>()
            val written = ByteArrayOutputStream()
            val output =
                object : OutputStream() {
                    override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

                    override fun write(
                        bytes: ByteArray,
                        offset: Int,
                        length: Int,
                    ) {
                        calls += "write"
                        written.write(bytes, offset, length)
                    }

                    override fun flush() {
                        calls += "flush"
                    }
                }

            UserPreferencesSerializer.writeTo(UserPreferences.parseFrom(healthyFile), output)

            assertEquals("flush", calls.last())
            assertArrayEquals(healthyFile, written.toByteArray())
        }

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
