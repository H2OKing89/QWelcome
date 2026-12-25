package com.kingpaging.qwelcome.data

object MessageTemplate {
    /** Every space a text can bring along. A list, because Android and the computer read \s and \w differently. */
    internal const val SPACES =
        " \t\u00A0\u1680\u2000\u2001\u2002\u2003\u2004\u2005\u2006\u2007\u2008\u2009\u200A\u202F\u205F\u3000"
    private const val GAP = "[$SPACES\u000B\u000C\r\n]*"
    private const val MAX_BROKEN_LENGTH = 40
    private const val MAX_BROKEN_SHOWN = 3
    private val PLACEHOLDER = Regex("""\{\{$GAP([A-Za-z0-9_]+)$GAP\}\}""")
    private const val OPEN_NETWORK_PASSWORD = "No password - open network"

    /** Placeholder keys - single source of truth */
    const val KEY_CUSTOMER_NAME = "{{ customer_name }}"
    const val KEY_SSID = "{{ ssid }}"
    const val KEY_PASSWORD = "{{ password }}"
    const val KEY_ACCOUNT_NUMBER = "{{ account_number }}"
    const val KEY_TECH_SIGNATURE = "{{ tech_signature }}"

    /** Available placeholders for templates (key to description) */
    val PLACEHOLDERS =
        listOf(
            KEY_CUSTOMER_NAME to "Customer's name",
            KEY_SSID to "WiFi network name",
            KEY_PASSWORD to "WiFi password",
            KEY_ACCOUNT_NUMBER to "Account number",
            KEY_TECH_SIGNATURE to "Tech signature (name, title, dept)",
        )

    private val KNOWN_NAMES = PLACEHOLDERS.map { (key, _) -> rawKey(key) }

    /** What is left of a mistyped variable: double braces on either side, or a known name in single ones. */
    private val BROKEN =
        Regex(
            """\{\{[^\{\}\r\n]{0,$MAX_BROKEN_LENGTH}\}{0,2}""" +
                """|\{[^\{\}\r\n]{0,$MAX_BROKEN_LENGTH}\}\}""" +
                """|[^\{\}\r\n$SPACES]{0,$MAX_BROKEN_LENGTH}[$SPACES]{0,3}\}\}""" +
                """|\{$GAP(${KNOWN_NAMES.joinToString("|") { it.replace("_", "[${SPACES}_-]?") }})$GAP\}""",
            RegexOption.IGNORE_CASE,
        )

    /**
     * Generate message by applying placeholders to the template.
     *
     * @param template The template string with placeholders
     * @param data Customer data to fill in
     * @param techProfile Tech profile for signature placeholder (optional)
     */
    fun generate(
        template: String,
        data: CustomerData,
        techProfile: TechProfile? = null,
    ): String = applyPlaceholders(template, data, techProfile)

    fun usesPlaceholder(
        template: String,
        placeholder: String,
    ): Boolean {
        val key = rawKey(placeholder)
        return PLACEHOLDER.findAll(template).any { it.groupValues[1] == key }
    }

    /** Spells every variable `{{ name }}`, as the rest of the app expects it. */
    fun normalize(template: String): String = template.replace(PLACEHOLDER) { "{{ ${it.groupValues[1]} }}" }

    /** The first few pieces that look like a variable but are none, as they stand in the text. */
    fun findBrokenPlaceholders(template: String): List<String> {
        val withoutKnown =
            template.replace(PLACEHOLDER) { if (it.groupValues[1] in KNOWN_NAMES) " " else it.value }
        return BROKEN
            .findAll(withoutKnown)
            .map { match -> match.value.trim { it in SPACES || it == '\r' || it == '\n' } }
            .distinct()
            .take(MAX_BROKEN_SHOWN)
            .toList()
    }

    private fun applyPlaceholders(
        template: String,
        data: CustomerData,
        techProfile: TechProfile?,
    ): String {
        val valueMap =
            mapOf(
                rawKey(KEY_CUSTOMER_NAME) to data.customerName,
                rawKey(KEY_SSID) to data.ssid,
                rawKey(KEY_PASSWORD) to if (data.isOpenNetwork) OPEN_NETWORK_PASSWORD else data.password,
                rawKey(KEY_ACCOUNT_NUMBER) to data.accountNumber,
                rawKey(KEY_TECH_SIGNATURE) to techProfile?.let(::buildTechSignature).orEmpty(),
            )

        return template.replace(PLACEHOLDER) { match ->
            valueMap[match.groupValues[1]] ?: ""
        }
    }

    private fun rawKey(placeholder: String): String =
        placeholder
            .removePrefix("{{")
            .removeSuffix("}}")
            .trim()

    /**
     * Builds a formatted tech signature from profile info.
     * Format: "Name\nTitle\nDepartment" - each non-empty field on its own line.
     */
    private fun buildTechSignature(profile: TechProfile): String =
        listOf(profile.name, profile.title, profile.dept)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
}
