package com.kingpaging.qwelcome.data

/** Made-up templates for the tests of shared templates. */
internal object SharedSamples {
    const val NAME = "Residential install"
    const val TEXT =
        "Hi {{ customer_name }}, it's great to have you with us. Your fiber internet is ready.\n\n" +
            "Network: {{ ssid }}\nPassword: {{ password }}\n\n{{ tech_signature }}"
    const val EMOJI_TEXT =
        "Welcome, {{ customer_name }}! \uD83C\uDF89\n\n\uD83D\uDCF6 Wi-Fi Network (SSID): {{ ssid }}\n" +
            "\uD83D\uDD11 Password: {{ password }}\n\nWelcome aboard \u2014 let it begin! \uD83D\uDE80"

    fun template(
        id: String,
        name: String,
        content: String,
    ) = Template(id = id, name = name, content = content, createdAt = "2026-01-01T00:00:00Z")
}
