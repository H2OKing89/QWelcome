package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.testutil.BrokenDetailCases
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateProblemsTest {
    private val resources = FakeResourceProvider()

    @Test
    fun `every slip is named as it stands in the text`() {
        BrokenDetailCases.cases.forEach { (text, broken) ->
            assertEquals(text, broken, MessageTemplate.findBrokenPlaceholders(text))
        }
    }

    @Test
    fun `a correct message has no problems`() {
        assertTrue(TemplateProblems.of("Hi {{ customer_name }}, {{ ssid }}").isEmpty)
    }

    @Test
    fun `missing and broken details are both described`() {
        val problems = TemplateProblems.of("Hi {{ customer_name }}, {{ sid }}")

        assertFalse(problems.isEmpty)
        val missing =
            resources.getString(
                R.string.error_template_missing_placeholders,
                resources.getString(R.string.label_placeholder_ssid),
            )
        val broken = resources.getString(R.string.error_template_broken_details, "{{ sid }}")
        assertEquals("$missing. $broken", problems.describe(resources))
    }

    // Takes 1 to 5 seconds, depending on the machine. Going over the text again and again would take far longer.
    @Test(timeout = 30_000)
    fun `endless text without an end is read quickly`() {
        listOf("{", "}", "a", " ", "{ ", "{{ a").forEach { MessageTemplate.findBrokenPlaceholders(it.repeat(200_000)) }
    }
}
