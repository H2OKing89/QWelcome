package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.data.MessageTemplate.KEY_ACCOUNT_NUMBER
import com.kingpaging.qwelcome.data.MessageTemplate.KEY_CUSTOMER_NAME
import com.kingpaging.qwelcome.data.MessageTemplate.KEY_PASSWORD
import com.kingpaging.qwelcome.data.MessageTemplate.KEY_SSID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsInLinksTest {
    @Test
    fun details_inside_a_web_address_are_found() {
        val cases =
            mapOf(
                "Save: https://setup.example.invalid/w?n={{ ssid }}&k={{ password }}&a={{account_number}}" to
                    listOf(KEY_SSID, KEY_PASSWORD, KEY_ACCOUNT_NUMBER),
                "www.example.com/{{ customer_name }}" to listOf(KEY_CUSTOMER_NAME),
                "example.com/?{{ ssid }}" to listOf(KEY_SSID),
                "example.com:8080/{{ ssid }}" to listOf(KEY_SSID),
                "example.com#{{ password }}" to listOf(KEY_PASSWORD),
                "{{ password }}.evil.example" to listOf(KEY_PASSWORD),
                "192.0.2.1/setup?p={{ password }}" to listOf(KEY_PASSWORD),
                "192.0.2.1:8080/{{ ssid }}" to listOf(KEY_SSID),
                "HTTPS://E.example/{{ ssid }}" to listOf(KEY_SSID),
                "https://x.example/{{\u200B password }}" to listOf(KEY_PASSWORD),
            )
        cases.forEach { (text, details) -> assertEquals(text, details, detailsInLinks(text)) }
    }

    @Test
    fun ordinary_messages_are_left_alone() {
        val fine =
            listOf(
                "https://example.com/hi {{ customer_name }}",
                "Router 192.0.2.1 {{ ssid }}",
                "See www.example.com\n{{ ssid }}",
                "Network:{{ ssid }}.Password:{{ password }}",
                "is ready.Network:{{ ssid }}",
                "{{ ssid }}/{{ password }}",
                "Hi {{ customer_name }}!Welcome.",
                "https://example.com/{{ tech_signature }}",
                "help@example.com {{ account_number }}",
                SharedSamples.TEXT,
                SharedSamples.EMOJI_TEXT,
            )
        fine.forEach { assertEquals(it, emptyList<String>(), detailsInLinks(it)) }
    }

    @Test
    fun such_a_template_needs_fixing() {
        val start = "Hi {{ customer_name }}, {{ ssid }}"
        assertEquals(listOf(KEY_PASSWORD), TemplateProblems.of("$start https://x.example/{{ password }}").inLinks)
        assertTrue(TemplateProblems.of("Hello by QKing template: X\n$start").hasSharedTitle)
    }
}
