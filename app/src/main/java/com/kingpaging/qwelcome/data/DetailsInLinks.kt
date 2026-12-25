package com.kingpaging.qwelcome.data

// One private character stands for each detail, so that its braces and spaces do not split the address.
private const val FIRST_MARK = '\uE000'
private val WEB_ADDRESS =
    Regex(
        """://|\b[0-9]{1,3}(\.[0-9]{1,3}){3}(:[0-9]+)?[/?#]""" +
            """|www\.|[\p{L}0-9\-]\.\p{L}{2,}(:[0-9]+)?[/?#]|[\uE000-\uE00F][\p{L}0-9\-]*\.[\p{L}0-9\-]+\.\p{L}{2,}""",
        RegexOption.IGNORE_CASE,
    )

/** Customer details that stand inside a web address: whoever owns that website would get them. */
internal fun detailsInLinks(content: String): List<String> {
    val details = MessageTemplate.PLACEHOLDERS.map { (key, _) -> key }
    val marked =
        details.foldIndexed(TemplateText.clean(content)) { index, text, key ->
            text.replace(key, (FIRST_MARK + index).toString())
        }
    val links = marked.split(' ', '\n', '\t').filter(WEB_ADDRESS::containsMatchIn).joinToString("")
    return details.filterIndexed { index, key ->
        key != MessageTemplate.KEY_TECH_SIGNATURE &&
            FIRST_MARK + index in links
    }
}
