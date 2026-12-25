package com.kingpaging.qwelcome.util

object StringUtils {
    private val WORD_START = Regex("""(^|[\s\-'’./(])(\p{L})""")
    private val POSSESSIVE = Regex("""(['’])S(?!\p{L})""")
    private val GENERATION = Regex("""(?<=\s)(Ii|Iii|Iv)(?![\p{L}'’])""")
    private val FIRST_WORD = Regex("""^\p{L}{2}(?![\p{L}'’.])""")

    /** First words of two letters without a vowel that are no initials: titles, and the surname Ng. */
    private val NO_INITIALS = setOf("mr", "ms", "dr", "st", "jr", "sr", "mc", "ng")
    private const val VOWELS = "aeiouy"

    /**
     * Converts a name to Title Case.
     * "JORDAN EXAMPLE" -> "Jordan Example"
     * "mary-jane watson" -> "Mary-Jane Watson"
     * "TJ EXAMPLE III" -> "TJ Example III"
     * "J.R. EXAMPLE" -> "J.R. Example"
     */
    fun toTitleCase(input: String): String =
        input
            .lowercase()
            .replace(WORD_START) { it.groupValues[1] + it.groupValues[2].replaceFirstChar(Char::titlecase) }
            .replace(POSSESSIVE) { it.groupValues[1] + "s" }
            .replace(GENERATION) { it.value.uppercase() }
            .replace(FIRST_WORD) { if (it.value.looksLikeInitials()) it.value.uppercase() else it.value }

    private fun String.looksLikeInitials(): Boolean =
        lowercase().let { word -> word !in NO_INITIALS && word.all { it in 'a'..'z' && it !in VOWELS } }
}
