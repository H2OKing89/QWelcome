package com.kingpaging.qwelcome.testutil

/**
 * Texts and the pieces of them that must be named. Run on the computer and on a phone, because their
 * pattern engines are not the same.
 */
object BrokenDetailCases {
    const val NO_BREAK_SPACE = '\u00A0'

    val cases: Map<String, List<String>> =
        mapOf(
            // Slips
            "Key: {{ pasword }}" to listOf("{{ pasword }}"),
            "Key: {{ Password }}" to listOf("{{ Password }}"),
            "Key: {{ password }, bye" to listOf("{{ password }"),
            "Key: { password }}, bye" to listOf("{ password }}"),
            "Key: password }}, bye" to listOf("password }}"),
            "Key: {password}" to listOf("{password}"),
            "Key: { SSID }" to listOf("{ SSID }"),
            "{account number} {tech-signature}" to listOf("{account number}", "{tech-signature}"),
            "{{ account number }}" to listOf("{{ account number }}"),
            "{{ pässword }}" to listOf("{{ pässword }}"),
            "{{ \u200Bssid }}" to listOf("{{ \u200Bssid }}"),
            "{{}} and {{ }}" to listOf("{{}}", "{{ }}"),
            "{{ pasword }} {{ pasword }}" to listOf("{{ pasword }}"),
            "{{ a }} {{ b }} {{ c }} {{ d }}" to listOf("{{ a }}", "{{ b }}", "{{ c }}"),
            // Right as they are
            "Hi {{ customer_name }}, {{ssid}} {{  password}}" to emptyList(),
            "{{ account_number }}\n{{ tech_signature }}" to emptyList(),
            "{{${NO_BREAK_SPACE}ssid$NO_BREAK_SPACE}}" to emptyList(),
            "{{\ncustomer_name }}" to emptyList(),
            "{{\u000Bssid\u000C}}" to emptyList(),
            "Smile {: or {1} or a}b or {see below}" to emptyList(),
            "No details at all" to emptyList(),
            "" to emptyList(),
        )
}
