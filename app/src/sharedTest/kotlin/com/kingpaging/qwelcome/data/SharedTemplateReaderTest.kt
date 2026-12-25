package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.data.SharedSamples.TEXT
import com.kingpaging.qwelcome.data.SharedSamples.template
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedTemplateReaderTest {
    @OptIn(ExperimentalSerializationApi::class)
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            prettyPrint = true
            encodeDefaults = true
            exceptionsWithDebugInfo = false
        }
    private val reader = SharedTemplateReader(json, nameIfMissing = "Shared template")
    private val mine =
        Template(
            id = "11111111-0000-4000-8000-000000000001",
            name = "Repair visit",
            content = "{{ customer_name }} {{ ssid }}",
            slug = "jordan_example_visit",
            tags = listOf("Residential"),
            sortOrder = 7,
        )
    private val pack = json.encodeToString(TemplatePack.create(listOf(mine), appVersion = "2.8.0"))
    private val backup = json.encodeToString(FullBackup.create(TechProfile("Sam Lee", "Tech", "Fiber"), listOf(mine)))

    private fun templates(text: String) = reader.read(text) as SharedRead.Templates

    @Test
    fun reads_a_pack_also_with_words_around_it() {
        val texts =
            mapOf(
                "as exported" to pack,
                "name in front" to "Pat Sample: $pack",
                "signature behind" to "$pack\n--\nSent from my phone",
                "other spaces" to pack.replace("    ", "\u00A0\u00A0\u00A0\u00A0"),
                "mark in front" to "\uFEFF$pack",
                "title line in front" to "Hello by QKing template: here is the file\n$pack",
                "keys without quotes" to pack.replace(Regex("\"(\\w+)\": "), "$1: "),
                "Windows line ends" to pack.replace("\n", "\r\n"),
            )
        texts.forEach { (what, text) ->
            val read = templates(text).templates.single()
            assertEquals(what, listOf(mine.id, mine.name, mine.content), listOf(read.id, read.name, read.content))
            assertNull(what, read.slug)
            assertTrue(what, read.tags.isEmpty() && read.sortOrder == 0)
        }
    }

    @Test
    fun a_full_backup_gives_only_its_templates() {
        assertTrue(templates(backup).fromFullBackup)
        assertEquals(listOf(mine.name), templates(backup).templates.map { it.name })
        assertFalse(templates(pack).fromFullBackup)
    }

    @Test
    fun a_shared_file_can_be_read_by_2_8_0_and_tells_nothing_private() {
        val shared = json.encodeToString(TemplatePack.create(listOf(mine).map { it.forSharing() }))
        assertEquals(listOf(mine.name), json.decodeFromString<TemplatePack>(shared).templates.map { it.name })
        assertFalse(listOf("Residential", "jordan").any { it in shared })
    }

    @Test
    fun says_why_nothing_can_be_added() {
        val newer = { text: String -> text.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2") }
        val unknownKind = pack.replace("template-pack", "sign")
        val many = List(MAX_SHARED_TEMPLATES + 1) { template("$it", "T$it", "{{ ssid }} $it") }
        val long = template("x", "Long", "x".repeat(MAX_SHARED_CONTENT_LENGTH + 1))
        val cases =
            listOf(
                pack.take(200) to SharedRead.Unusable.DAMAGED,
                pack.replace('"', '\u201C') to SharedRead.Unusable.DAMAGED,
                pack.replace(mine.content, "\u200B") to SharedRead.Unusable.DAMAGED,
                unknownKind to SharedRead.Unusable.DAMAGED,
                newer(unknownKind) to SharedRead.Unusable.NEWER,
                "{\"a\": 1}" to SharedRead.Unusable.NOT_FOUND,
                "" to SharedRead.Unusable.NOT_FOUND,
                "Hi Jordan Example, network Example-Home-5G" to SharedRead.Unusable.NOT_FOUND,
                json.encodeToString(TemplatePack.create(emptyList())) to SharedRead.Unusable.NOT_FOUND,
                json.encodeToString(TemplatePack.create(many)) to SharedRead.Unusable.TOO_BIG,
                json.encodeToString(TemplatePack.create(listOf(long))) to SharedRead.Unusable.TOO_BIG,
                "x".repeat(MAX_SHARED_LENGTH + 1) to SharedRead.Unusable.TOO_BIG,
            )
        cases.forEach { (text, reason) -> assertEquals(text.take(60), reason, reader.read(text)) }
        assertTrue(templates(newer(pack)).fromNewerApp)
    }

    @Test
    fun words_of_an_export_inside_a_message_do_no_harm() {
        val content = "Hi {{ customer_name }}, {{ ssid }}. schemaVersion {\"templates\"} template-pack"
        val read = templates(TemplateText.write(template("a", "techProfile", content)))
        assertEquals(listOf("techProfile" to content), read.templates.map { it.name to it.content })

        val untitled =
            listOf(
                "Hi {{ customer_name }} {{ ssid }}. {\"templates\":\"example\"}",
                "The template-pack is ready for {{ customer_name }} on {{ ssid }}.",
                "Our \"templates\" are ready, {{ customer_name }}: {{ ssid }}",
            )
        untitled.forEach { assertEquals(it, templates(it).templates.single().content) }
        val message = TemplateText.write(mine)
        val chat = "{\"note\": \"see templates\"}\n$message"
        assertEquals(listOf(mine.content), templates(chat).templates.map { it.content })
    }

    @Test
    fun an_export_without_its_version_is_damaged_and_never_a_message() {
        for (export in listOf(pack, backup)) {
            val withoutVersion = export.replace(Regex("\"schemaVersion\": 1,"), "")
            assertEquals(SharedRead.Unusable.DAMAGED, reader.read(withoutVersion))
            assertEquals(SharedRead.Unusable.DAMAGED, reader.read(export.trimStart().drop(1)))
        }
    }

    @Test
    fun a_title_inside_a_broken_export_does_not_make_it_a_message() {
        val titled = mine.copy(name = "Hello by QKing template: Visit")
        val export = json.encodeToString(TemplatePack.create(listOf(titled)))
        assertEquals(SharedRead.Unusable.DAMAGED, reader.read(export.drop(1)))
    }

    @Test
    fun marks_a_text_without_title_or_end() {
        val message = TemplateText.write(template("a", "Residential install", TEXT))
        val cutOff = templates(message.substringBefore("Password:"))
        assertEquals(setOf(cutOff.templates.single().id), cutOff.cutOffIds)
        assertFalse(cutOff.isUntitled)
        val untitled = templates(TEXT)
        assertTrue(untitled.isUntitled)
        assertEquals("Shared template", untitled.templates.single().name)
    }

    @Test(timeout = 20_000)
    fun files_made_to_choke_the_app_are_refused_quickly() {
        val start = "{\"schemaVersion\":1,\"kind\":\"template-pack\","
        val tiny = List(35_000) { "{\"name\":\"a\",\"content\":\"b\"}" }.joinToString(",")
        assertEquals(SharedRead.Unusable.TOO_BIG, reader.read("$start\"templates\":[$tiny]}"))
        val nested = "[".repeat(400_000) + "]".repeat(400_000)
        reader.read("$start\"x\":$nested,\"templates\":[]}")
    }
}
