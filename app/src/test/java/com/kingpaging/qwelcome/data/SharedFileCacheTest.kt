package com.kingpaging.qwelcome.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDateTime

class SharedFileCacheTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var now = System.currentTimeMillis()
    private val cache by lazy { SharedFileCache(folder.root.resolve("shared_files")) { now } }

    @Test
    fun `two shares under one name do not meet`() {
        val first = cache.write("template.json", "one")
        val second = cache.write("template.json", "two")

        assertNotEquals(first, second)
        assertEquals(listOf("one", "two"), listOf(first.readText(), second.readText()))
        assertEquals("template.json", second.name)
    }

    @Test
    fun `a file and its folder are gone after a day`() {
        val old = cache.write("template.json", "one")
        now += QrCodeShareCache.SHARE_RETENTION_MILLIS - 1_000
        val fresh = cache.write("template.json", "two")
        assertTrue(old.exists())

        now += 60_000
        cache.pruneExpired()

        assertFalse(old.parentFile!!.exists())
        assertTrue(fresh.exists())
    }

    @Test
    fun `file names stay readable and safe`() {
        val time = LocalDateTime.of(2026, 12, 25, 10, 30)
        val names =
            mapOf(
                "Residential install" to "Residential-install",
                "Default (Copy)" to "Default-Copy",
                "Résidential – 5G!" to "Residential-5G",
                "🎉" to "2026-12-25_103000",
                "../../etc/passwd" to "etc-passwd",
            )
        names.forEach { (name, expected) ->
            assertEquals("Hello-by-QKing-template_$expected.json", templateFileName(listOf(name), time))
        }
        assertEquals("Hello-by-QKing-templates_2026-12-25_103000.json", templateFileName(listOf("A", "B"), time))
    }
}
