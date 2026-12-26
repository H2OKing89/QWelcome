package com.kingpaging.qwelcome.ui.templates

import androidx.compose.ui.graphics.Color
import com.kingpaging.qwelcome.data.PLACEHOLDER_LABELS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReadableTemplateTest {
    private val names = PLACEHOLDER_LABELS.keys.associateWith { "<" + it.filter(Char::isLetter) + ">" }

    @Test
    fun `every detail shows its name in colour and never its code`() {
        val content = names.keys.joinToString(" and ", prefix = "Hi ", postfix = "!")

        val shown = namedDetails(content, names, Color.Red)

        assertEquals(names.values.joinToString(" and ", prefix = "Hi ", postfix = "!"), shown.text)
        assertFalse("{{" in shown.text || "_" in shown.text)
        assertEquals(names.values.toList(), shown.spanStyles.map { shown.text.substring(it.start, it.end) })
    }

    @Test
    fun `details without spaces are named too and misspelled ones stay visible`() {
        val shown = namedDetails("{{ssid}} {{ pasword }} $1", names, Color.Red)

        assertEquals("<ssid> {{ pasword }} $1", shown.text)
    }

    @Test
    fun `text without details is unchanged`() {
        assertEquals("Hello", namedDetails("Hello", names, Color.Red).text)
        assertEquals("", namedDetails("", names, Color.Red).text)
    }
}
