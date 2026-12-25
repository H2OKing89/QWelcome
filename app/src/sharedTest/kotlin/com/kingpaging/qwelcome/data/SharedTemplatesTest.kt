package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.data.SharedSamples.EMOJI_TEXT
import com.kingpaging.qwelcome.data.SharedSamples.NAME
import com.kingpaging.qwelcome.data.SharedSamples.TEXT
import com.kingpaging.qwelcome.data.SharedSamples.template
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SharedTemplatesTest {
    private val builtIn = template(DEFAULT_TEMPLATE_ID, "Default", EMOJI_TEXT)
    private val one = template(ID_ONE, NAME, TEXT).copy(tags = listOf("Residential"), slug = "jordan_example_visit")
    private val two = template(ID_TWO, "Business install", "Dear {{ customer_name }}, {{ ssid }}")
    private val mine = listOf(builtIn, one, two)
    private val fresh = template(ID_NEW, "Repair visit", "{{ customer_name }} {{ ssid }} is back")
    private val newer = one.copy(content = "$TEXT\nSee you!")

    private fun plan(
        incoming: List<Template>,
        mine: List<Template> = this.mine,
        inUse: String = ID_ONE,
        replace: Map<String, Template> = emptyMap(),
    ) = planSharedTemplates(checkNotNull(cleanSharedTemplates(incoming, "Shared template")), mine, inUse, replace)

    private fun changed(
        incoming: Template,
        mine: List<Template> = this.mine,
        inUse: String = ID_ONE,
        replace: Map<String, Template> = emptyMap(),
    ) = plan(listOf(incoming), mine, inUse, replace).single() as SharedOutcome.Changed

    private fun added(incoming: Template) = plan(listOf(incoming)).single() as SharedOutcome.Added

    @Test
    fun a_new_template_keeps_its_name_and_id() {
        val stored = added(fresh).stored
        assertEquals(listOf(ID_NEW, "Repair visit", fresh.content), listOf(stored.id, stored.name, stored.content))
    }

    @Test
    fun the_same_text_is_not_added_twice() {
        val hardlyDifferent =
            TEXT.replace("\n", " \r\n").replace("{{ ssid }}", "{{ssid}}").replace("Your", "Y\u200Dour") + "\n\n"
        val same = listOf(one, template(ID_NEW, "Fiber", TEXT), template(ID_NEW, "Fiber", hardlyDifferent))
        same.forEach { assertEquals(one, (plan(listOf(it)).single() as SharedOutcome.AlreadyThere).mine) }
        val copyOfBuiltIn = plan(listOf(template(ID_NEW, "Default (Copy)", EMOJI_TEXT))).single()
        assertEquals(builtIn, (copyOfBuiltIn as SharedOutcome.AlreadyThere).mine)
        assertNull(copyOfBuiltIn.toStore)
        assertEquals(1, plan(listOf(fresh, fresh.copy(id = ID_OTHER, name = "Other"))).size)
    }

    @Test
    fun a_changed_template_is_kept_beside_mine_unless_replace_is_chosen() {
        val both = changed(newer)
        assertTrue(both.canReplace && !both.replacesMine)
        assertEquals(one, both.mine)
        assertEquals("$NAME (2)", both.stored.name)
        assertNotEquals(ID_ONE, both.stored.id)
        val blankLine = one.copy(content = TEXT.replace("Network", "\nNetwork"))
        assertFalse(changed(blankLine).replacesMine)
        assertEquals("residential INSTALL (2)", changed(template(ID_NEW, "residential INSTALL ", "$TEXT!")).stored.name)
    }

    @Test
    fun replacing_changes_only_the_text() {
        for (name in listOf("Repair visit", two.name)) {
            val outcome = changed(newer.copy(name = name), replace = mapOf(ID_ONE to one))
            assertTrue(outcome.replacesMine)
            assertEquals(one.copy(content = newer.content, modifiedAt = outcome.stored.modifiedAt), outcome.stored)
        }
    }

    @Test
    fun mine_is_kept_when_it_changed_since_the_page_was_shown() {
        val edited = listOf(builtIn, one.copy(content = "$TEXT edited"), two)
        assertFalse(changed(newer, edited, replace = mapOf(ID_ONE to one)).replacesMine)
    }

    @Test
    fun replacing_is_not_offered_when_it_is_unclear_or_would_break_the_message() {
        val twin = template(ID_OTHER, NAME, "{{ customer_name }} {{ ssid }} other")
        val sameName = template(ID_NEW, NAME, "$TEXT!")
        assertFalse(changed(sameName, mine + twin, replace = mapOf(ID_NEW to one)).canReplace)
        val withLink = newer.copy(content = "$TEXT https://example.invalid/?k={{ password }}")
        assertFalse(changed(withLink, replace = mapOf(ID_ONE to one)).canReplace)
    }

    @Test
    fun the_next_version_is_meant_for_the_copy_that_customers_get() {
        val second = template(ID_OTHER, "$NAME (2)", "$TEXT\nversion 2")
        val inUse = changed(newer, mine + second, inUse = ID_OTHER)
        assertEquals(second, inUse.mine)
        assertEquals("$NAME (3)", inUse.stored.name)
        assertEquals(second, changed(template(ID_NEW, NAME, newer.content), mine + second, inUse = ID_OTHER).mine)
        assertEquals(one, changed(newer, mine + second, inUse = ID_ONE).mine)
        val both = plan(listOf(newer, second.copy(content = "$TEXT\nversion 3")), mine + second, inUse = ID_OTHER)
        assertEquals(listOf(one, second), both.map { (it as SharedOutcome.Changed).mine })
    }

    @Test
    fun ids_come_before_names_whatever_the_order() {
        val (first, second) = plan(listOf(template(ID_NEW, NAME, "$TEXT\nby name"), newer))
        assertEquals("$NAME (2)", (first as SharedOutcome.Added).stored.name)
        assertEquals(one, (second as SharedOutcome.Changed).mine)
        assertTrue(second.canReplace)
    }

    @Test
    fun one_of_mine_is_replaced_once_only() {
        val incoming = listOf(template(ID_NEW, NAME, "$TEXT\n1"), template(ID_OTHER, NAME, "$TEXT\n2"))
        val outcomes =
            plan(
                incoming,
                replace = mapOf(ID_NEW to one, ID_OTHER to one),
            ).map { it as SharedOutcome.Changed }
        assertEquals(listOf(true, false), outcomes.map { it.replacesMine })
        assertFalse(outcomes[1].canReplace)
    }

    @Test
    fun two_new_ones_with_one_name_get_a_number() {
        val text = "{{ customer_name }} {{ ssid }}"
        val outcomes = plan(listOf(template(ID_NEW, "V", "$text 1"), template(ID_OTHER, "V", "$text 2")))
        assertEquals(listOf("V", "V (2)"), outcomes.map { it.toStore?.name })
        assertEquals("Default (2)", added(template(ID_NEW, "Default", "$text x")).stored.name)
    }

    @Test(timeout = 10_000)
    fun a_name_that_grows_when_compared_still_gets_a_number() {
        val ligatures = "\uFB03".repeat(20)
        val text = "{{ customer_name }} {{ ssid }}"
        val outcomes = plan(listOf(template(ID_NEW, ligatures, "$text 1"), template(ID_OTHER, ligatures, "$text 2")))
        assertEquals(listOf(ligatures, "$ligatures (2)"), outcomes.map { it.toStore?.name })
    }

    @Test
    fun a_text_is_kept_when_the_only_template_with_it_is_replaced() {
        val sameAsOne = template(ID_NEW, "Fiber", TEXT)
        val outcomes = plan(listOf(sameAsOne, newer), replace = mapOf(ID_ONE to one))
        assertEquals(listOf(TEXT, newer.content), outcomes.map { it.toStore?.content })
        assertEquals("Fiber", outcomes[0].toStore?.name)
        assertNull(plan(listOf(sameAsOne, newer))[0].toStore)

        val copy = template(ID_OTHER, "Copy", TEXT)
        for (library in listOf(listOf(copy, one), listOf(one, copy))) {
            for (incoming in listOf(listOf(sameAsOne, newer), listOf(newer, sameAsOne))) {
                val outcomes = plan(incoming, library, replace = mapOf(ID_ONE to one))
                assertEquals(copy, outcomes.filterIsInstance<SharedOutcome.AlreadyThere>().single().mine)
            }
        }
    }

    @Test
    fun names_that_look_alike_are_recognized() {
        val lookAlike =
            listOf(
                "Residential\u200B install",
                "\u202EResidential install",
                "Residential install\n",
                "Residential  install",
                "Residential\u00A0install",
                "Residential\u3164 install",
                "Residential\u200C install",
                "Resi\u061Cdential install",
                "\uFF32esidential install",
                "Residential install\uDB40\uDC41",
                "Residential install\uFE0F",
            )
        lookAlike.forEach { name ->
            val outcome = changed(template(ID_NEW, name, "$TEXT!"))
            assertEquals(name, one, outcome.mine)
            assertTrue(name, outcome.stored.name.endsWith("(2)"))
        }
    }

    @Test
    fun nothing_strange_reaches_the_library() {
        assertEquals("Repair visit", added(fresh.copy(name = "Repair\nvisit")).stored.name)
        assertEquals("Shared template", added(fresh.copy(name = "\u200B\u2800\u200D ")).stored.name)
        assertNull(cleanSharedTemplates(listOf(fresh.copy(content = "\u200B\u3164 \n\u200D")), "S"))
        val strangeIds = listOf("template_limit_warning", "default ", "default", "__new__", "", "x".repeat(100_000))
        strangeIds.forEach { assertEquals(UUID_LENGTH, added(fresh.copy(id = it)).stored.id.length) }
        val repeated = cleanSharedTemplates(listOf(fresh, fresh.copy(content = "{{ ssid }}")), "S").orEmpty()
        assertEquals(ID_NEW, repeated[0].id)
        assertNotEquals(ID_NEW, repeated[1].id)
    }

    @Test
    fun only_name_text_and_id_travel() {
        val shared = one.forSharing()
        assertEquals(listOf(one.id, one.name, one.content), listOf(shared.id, shared.name, shared.content))
        assertTrue(shared.tags.isEmpty() && shared.slug == null && shared.createdAt != one.createdAt)
    }

    @Test
    fun free_names_fit_and_count_on() {
        val number = { it: Int -> " ($it)" }
        val copy = { it: Int -> if (it == 2) " (Copy)" else " (Copy ${it - 1})" }

        fun keys(vararg names: String) = names.map(TemplateText::nameKey).toSet()
        val longest = "x".repeat(MAX_TEMPLATE_NAME_LENGTH)
        assertEquals(
            "x".repeat(MAX_TEMPLATE_NAME_LENGTH - 4) + " (2)",
            freeTemplateName(longest, keys(longest), number),
        )
        assertEquals("X (3)", freeTemplateName("X (2)", keys("X", "X (2)"), number))
        assertEquals("A (Copy)", freeTemplateName("A", keys("A"), copy))
        assertEquals("A (Copy 2)", freeTemplateName("A", keys("A", "A (Copy)"), copy))
        val party = "\uD83C\uDF89"
        assertEquals("a".repeat(49) + party, ("a".repeat(49) + party + party).takeCodePoints())
    }

    @Test(timeout = 20_000)
    fun large_libraries_are_compared_quickly() {
        val text = "{{ customer_name }} {{ ssid }} number"
        val many = List(2_000) { template(UUID.randomUUID().toString(), "Template $it", "$text $it\n".repeat(6)) }
        assertEquals(many.size, plan(many.map { it.copy(content = it.content + "!") }, many).size)
    }

    private companion object {
        const val UUID_LENGTH = 36
        const val ID_ONE = "aaaaaaaa-0000-4000-8000-00000000000a"
        const val ID_TWO = "bbbbbbbb-0000-4000-8000-00000000000b"
        const val ID_OTHER = "cccccccc-0000-4000-8000-00000000000c"
        const val ID_NEW = "dddddddd-0000-4000-8000-00000000000d"
    }
}
