package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.data.SharedSamples.EMOJI_TEXT
import com.kingpaging.qwelcome.data.SharedSamples.NAME
import com.kingpaging.qwelcome.data.SharedSamples.TEXT
import com.kingpaging.qwelcome.data.SharedSamples.template
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs on the computer and on a phone: their pattern engines are not the same. */
class TemplateTextTest {
    private val message = TemplateText.write(template("a", NAME, TEXT))
    private val whole = listOf(SharedText(NAME, TEXT, isComplete = true))

    /** These messages stay in chats for years. When this test fails, old messages can no longer be read. */
    @Test
    fun the_text_format_is_a_promise() {
        val expected =
            "Hello by QKing template: V\n" +
                "To add it: hold this message, tap Copy. Open Hello, tap Template, then Paste a template. " +
                "Not there? Update Hello.\n\n----------\n{{ customer_name }} {{ ssid }}\n----------\nEnd of template"
        assertEquals(expected, TemplateText.write(template("a", "V", "{{ customer_name }} {{ ssid }}\n")))
    }

    @Test
    fun reads_what_it_wrote() {
        val ruled = "Welcome {{ customer_name }}\n----------\nNetwork: {{ ssid }}\n----------\nThanks!"
        val family = "{{ customer_name }} {{ ssid }} \uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67 \u2764\uFE0F"
        val broken = "{{ customer_name }} {{ pasword }} {{ account number }} {{ ssid }"
        for (content in listOf(TEXT, EMOJI_TEXT, ruled, family, broken, "{{ customer_name }}: {{ ssid }}")) {
            val read = TemplateText.read(TemplateText.write(template("x", "V", content)))
            assertEquals(listOf(SharedText("V", content, isComplete = true)), read)
        }
    }

    @Test
    fun reads_what_chat_and_mail_apps_make_of_it() {
        val changed =
            mapOf(
                "Windows line ends" to message.replace("\n", "\r\n"),
                "old line ends" to message.replace("\n", "\r"),
                "line separators" to message.replace("\n", "\u2028"),
                "mark in front" to "\uFEFF$message",
                "direction marks" to "\u200E\u2068$message\u2069",
                "other spaces in braces" to message.replace("{{ ", "{{\u00A0").replace(" }}", "\u00A0}}"),
                "tight and wide braces" to
                    message.replace("{{ ssid }}", "{{ssid}}").replace("{{ password }}", "{{   password }}"),
                "broken detail" to message.replace("{{ customer_name }}", "{{\ncustomer_name }}"),
                "sender in front" to "[12/25, 10:31 AM] Pat Sample: $message",
                "words around" to "try it\n$message\n10:32 AM\nThanks!",
                "forwarded mail" to
                    "---------- Forwarded message ---------\nFrom: Pat\nSubject: template\n\n$message\n\n--\nPat",
                "quoted mail" to message.lines().joinToString("\n") { "> $it" },
                "dashes merged" to message.replace("----------", "\u2014\u2014\u2014\u2014\u2014"),
                "dashes with spaces" to message.replace("----------", "\u2013 \u2013 \u2013"),
                "dashes swallowed" to message.replace("----------\n", ""),
                "capitals" to message.replace("Hello by QKing template", "HELLO BY QKING TEMPLATE"),
                "title with a dash" to message.replace("template: ", "template \u2013 "),
                "hint removed" to message.replace(Regex("To add it.*\n\n"), ""),
                "hint wrapped" to message.replace("then Paste a template", "then Paste a\ntemplate"),
                "hint wrapped, no dashes" to
                    message.replace("Not there? Update", "Not there?\nUpdate").replace("----------\n", ""),
                "no dashes, no blank line" to
                    message.replace("----------\n", "").replace("Hello.\n\n", "Hello.\n"),
                "longer hint of a later version" to message.replace(Regex("To add it.*\n"), "One\nTwo\nThree\n"),
                "talk before" to "Here is my Hello by QKing template - enjoy!\nSee you\n$message",
                "talk after" to "$message\nWas that the Hello by QKing template: the right one?\nBye",
            )
        changed.forEach { (what, text) -> assertEquals(what, whole, TemplateText.read(text)) }
    }

    @Test
    fun a_missing_end_or_title_is_told() {
        val cutOff = SharedText(NAME, TEXT.substringBefore("\nPassword:"), isComplete = false)
        assertEquals(listOf(cutOff), TemplateText.read(message.substringBefore("Password:")))
        assertEquals(listOf(SharedText(null, TEXT, isComplete = false)), TemplateText.read(TEXT))
        val withoutTitle = message.substring(message.indexOf("Hi {{"))
        assertEquals(listOf(SharedText(null, TEXT, isComplete = true)), TemplateText.read(withoutTitle))
        val withoutName = message.replace(": $NAME", ":")
        assertEquals(listOf(SharedText(null, TEXT, isComplete = true)), TemplateText.read(withoutName))
    }

    @Test
    fun two_messages_copied_together_are_two_templates() {
        val other = TemplateText.write(template("b", "Other", EMOJI_TEXT))
        assertEquals(listOf(NAME, "Other"), TemplateText.read("$message\n$other").map { it.name })
    }

    @Test
    fun other_texts_are_no_templates() {
        val others =
            listOf(
                "",
                " \n ",
                "(502) 555-0123",
                "Hi Jordan Example, your network is Example-Home-5G\nPassword: fiber-demo-2026",
                "Did you get the Hello by QKing template: the new one?\nCall me at (502) 555-0123",
                message.substringBefore("Hi {{"),
                message.substringBefore("{{"),
            )
        others.forEach { assertEquals(it, emptyList<SharedText>(), TemplateText.read(it)) }
    }

    @Test
    fun cleaning_takes_out_what_nobody_can_see() {
        val hidden =
            "\u061C\u034F\u115F\u1160\u180B\u180E\u2061\u2064\u206A\u206F\u2800\u3164\uFFA0\uFE00\uFE0E\u202E" +
                "\uD83C \uDB40\uDC41"
        assertEquals("a b", TemplateText.clean("a${hidden}b"))
        for (text in listOf(TEXT, EMOJI_TEXT, "{{\u200Bssid }}\r\n{{  }}")) {
            assertEquals(TemplateText.clean(text), TemplateText.clean(TemplateText.clean(text)))
        }
    }

    @Test
    fun the_title_is_found_inside_a_message() {
        assertTrue(TemplateText.hasTitle("x\n$message"))
        assertFalse(TemplateText.hasTitle(TEXT))
    }

    @Test(timeout = 20_000)
    fun a_megabyte_of_nonsense_is_read_quickly() {
        val nonsense =
            listOf(
                "-".repeat(1_000_000),
                "{{".repeat(500_000),
                " ".repeat(1_000_000),
                "Hello by QKing template: x\n".repeat(38_000),
            )
        nonsense.forEach { TemplateText.read(it) }
    }
}
