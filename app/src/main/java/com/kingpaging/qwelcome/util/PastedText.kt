package com.kingpaging.qwelcome.util

/**
 * What stands between two lines or two table cells in copied text. A field with one line keeps these
 * characters without showing them, or what comes after them.
 */
private val LINE_BREAKS = charArrayOf('\n', '\r', '\t', '\u000B', '\u000C', '\u2028', '\u2029')

private val SPACES_AND_BREAKS = Regex("[ \\u00A0\\t\\n\\u000B\\u000C\\r\\u2028\\u2029]+")

internal fun String.hasLineBreak(): Boolean = indexOfAny(LINE_BREAKS) >= 0

/**
 * For text that people read: each line break, with the spaces around it, becomes one space, and a
 * no-break space from a web page becomes a normal one. Typed spaces stay as they are.
 */
internal fun String.onOneLine(): String =
    SPACES_AND_BREAKS.replace(this) { spaces ->
        if (spaces.value.hasLineBreak()) " " else spaces.value.replace('\u00A0', ' ')
    }

/**
 * For Wi-Fi details: drops the line breaks before and after the value, and empty lines there. This is
 * the only silent change to a network name or password. A space beside the value can belong to it and
 * stays, and a break inside it stays for [WifiQrGenerator] to refuse.
 */
internal fun String.withoutOuterLineBreaks(): String {
    val firstSign = indexOfFirst { !it.isWhitespace() }
    val lastSign = indexOfLast { !it.isWhitespace() }
    val start = lastIndexOfAny(LINE_BREAKS, startIndex = firstSign) + 1
    val end = indexOfAny(LINE_BREAKS, startIndex = maxOf(lastSign, start))
    return if (end < 0) substring(start) else substring(start, end)
}

/**
 * Whether there is something in this text that nobody can see: a character without a sign of its own, or
 * a special space, which looks like a normal one. Web pages and documents put them into copied text.
 */
internal fun String.hasHiddenCharacter(): Boolean =
    codePoints().anyMatch { character ->
        when (Character.getType(character).toByte()) {
            Character.CONTROL, Character.FORMAT -> true
            Character.SPACE_SEPARATOR -> character != ' '.code
            else -> false
        }
    }
