package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.data.MessageTemplate.SPACES
import java.text.Normalizer

/** A template read from a chat or mail text. */
internal data class SharedText(
    /** Null when the title line is missing. */
    val name: String?,
    val content: String,
    /** False when the last line, "End of template", is missing. */
    val isComplete: Boolean,
)

/**
 * One template as a message that people can read and Hello can read back.
 *
 * These messages stay in chats for years: never change [TITLE] or [END], and keep reading what was sent before.
 */
@Suppress("TooManyFunctions")
internal object TemplateText {
    private const val TITLE = "Hello by QKing template"
    private const val HINT_START = "To add it"
    private const val HINT =
        "To add it: hold this message, tap Copy. Open Hello, tap Template, then Paste a template. " +
            "Not there? Update Hello."
    private const val END = "End of template"
    private const val RULE = "----------"
    private const val MIN_RULE_LENGTH = 3
    private const val MAX_INTRO_LINES = 3

    // A character list, because \s and \w mean different things on Android and on a computer.
    private const val DASHES = "-_=*~\u2010\u2011\u2012\u2013\u2014\u2015\u2212\u2500\u2501\u2E3A\u2E3B"
    private val ONE_SPACE = Regex("[$SPACES]")
    private val ANY_SPACE = Regex("[$SPACES\n]+")
    private val LINE_BREAK = Regex("\r\n|[\r\u000B\u000C\u0085\u2028\u2029]")

    // Control and format characters, half emoji, and letters that are drawn as nothing.
    private val INVISIBLE =
        Regex(
            "(?![\t\n\u200C\u200D])[\\p{Cc}\\p{Cf}\\p{Cs}\u034F\u115F\u1160\u17B4\u17B5\u180B-\u180F" +
                "\u2800\u3164\uFFA0\uFE00-\uFE0E\\x{E0000}-\\x{E0FFF}]",
        )

    // Emoji and some languages need these three, so they stay in the text and only comparing leaves them out.
    private val JOINERS = Regex("[\u200C\u200D\uFE0F]")
    private val VARIABLE = Regex("""\{\{([^{}]*)\}\}""")

    fun write(template: Template): String =
        "$TITLE: ${cleanName(template.name)}\n$HINT\n\n$RULE\n${template.content.trim('\n')}\n$RULE\n$END"

    /** Every template in [text], in order; empty when there is none. Words around them are ignored. */
    fun read(text: String): List<SharedText> {
        val lines = clean(text).split('\n')
        val starts = lines.indices.filter { titleOf(lines[it]) != null }
        if (starts.isEmpty()) {
            val content = body(lines)
            val usesDetail = MessageTemplate.PLACEHOLDERS.any { (key, _) -> key in content }
            return if (usesDetail) listOf(SharedText(null, content, lines.any(::isEnd))) else emptyList()
        }
        return starts
            .mapIndexed { index, start ->
                val quoted = lines[start].trimStart().startsWith(">")
                val block =
                    lines
                        .subList(start + 1, starts.getOrElse(index + 1) { lines.size })
                        .map { if (quoted) it.trimStart().removePrefix(">").removePrefix(" ") else it }
                SharedText(
                    name = titleOf(lines[start])?.ifEmpty { null },
                    content = body(block.drop(introLength(block))),
                    isComplete = block.any(::isEnd),
                )
                // Without a detail it is talk about a template, or only the beginning of one.
            }.filter { "{{" in it.content }
    }

    /** True for text that carries the title line, so it belongs in "Paste a template" and not in a message. */
    fun hasTitle(text: String): Boolean = clean(text).lineSequence().any { titleOf(it) != null }

    /** One kind of line end, `{{ name }}` spelled one way, no marks that make text look like something else. */
    fun clean(text: String): String =
        text
            .replace(LINE_BREAK, "\n")
            .replace(INVISIBLE, "")
            .replace(VARIABLE) { match -> "{{ ${match.groupValues[1].trim { it in SPACES || it == '\n' }} }}" }

    /** A name on one line, as it is stored and shown. */
    fun cleanName(name: String): String = clean(name).replace(ANY_SPACE, " ").trim().takeCodePoints()

    /** The same for two names that look the same in a list; empty when nothing of the name can be seen. */
    fun nameKey(name: String): String =
        // Not shortened again afterwards: one letter can become three, and the "(2)" at the end has to stay.
        clean(Normalizer.normalize(cleanName(name), Normalizer.Form.NFKC))
            .replace(JOINERS, "")
            .replace(ANY_SPACE, " ")
            .trim()
            .lowercase()

    /** The same for two texts that differ only in what nobody can see: odd spaces, or blank lines around. */
    fun comparable(text: String): String =
        clean(text)
            .replace(JOINERS, "")
            .replace(ONE_SPACE, " ")
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .trim('\n', ' ')

    private fun titleOf(line: String): String? {
        val plain = line.replace(ANY_SPACE, " ")
        val at = plain.indexOf(TITLE, ignoreCase = true)
        if (at < 0) return null
        val rest = plain.substring(at + TITLE.length).trimStart()
        return if (rest.firstOrNull() in listOf(':', '-', '\u2013', '\u2014')) rest.drop(1).trim() else null
    }

    /** Lines between the title and the message: hint, blank lines, first row of dashes. */
    @Suppress("ReturnCount")
    private fun introLength(block: List<String>): Int {
        var filled = 0
        for ((index, line) in block.withIndex()) {
            if (isRule(line)) return index + 1
            if (line.isNotBlank()) filled++
            if (filled > MAX_INTRO_LINES || "{{" in line) break
        }
        // Some apps swallow a row of dashes. The hint still has to go, up to the blank line after it.
        val first = block.indexOfFirst { it.isNotBlank() }
        if (first < 0 || !block[first].trim().startsWith(HINT_START, ignoreCase = true)) return 0
        val hint = block.drop(first).takeWhile { it.isNotBlank() && "{{" !in it }.size
        return first + if (hint <= MAX_INTRO_LINES) hint else 1
    }

    private fun body(lines: List<String>): String {
        val end = lines.indexOfLast(::isEnd)
        var message = (if (end >= 0) lines.take(end) else lines).dropLastWhile { it.isBlank() }
        if (end >= 0 && message.isNotEmpty() && isRule(message.last())) message = message.dropLast(1)
        return message.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }.joinToString("\n")
    }

    private fun isRule(line: String): Boolean {
        val marks = line.filterNot { it in SPACES }
        return marks.length >= MIN_RULE_LENGTH && marks.all { it in DASHES }
    }

    private fun isEnd(line: String): Boolean =
        line.filter(Char::isLetter).equals(END.filter(Char::isLetter), ignoreCase = true)
}
