package com.kingpaging.qwelcome.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupReviewTest {
    private val builtIn = template(DEFAULT_TEMPLATE_ID, "Default")
    private val install = template("install", "Install")
    private val repair = template("repair", "Repair")
    private val mine = TechProfile("Sam Lee", "Technician", "Example Fiber")

    @Test
    fun `every template says what happens to it, replaced ones first`() {
        val review =
            review(
                incoming = listOf(template("new", "New one"), install, repair.copy(content = "Other text")),
                inUseId = repair.id,
            )

        assertEquals(
            listOf(
                BackupTemplate(
                    repair.copy(content = "Other text"),
                    BackupChange.REPLACES,
                    mine = repair,
                    isInUse = true,
                ),
                BackupTemplate(template("new", "New one"), BackupChange.NEW),
                BackupTemplate(install, BackupChange.UNCHANGED, mine = install),
            ),
            review.templates,
        )
    }

    @Test
    fun `name, text and tags count as a change, dates do not`() {
        mapOf(
            install.copy(name = "Installation") to BackupChange.REPLACES,
            install.copy(content = "x") to BackupChange.REPLACES,
            install.copy(tags = listOf("Fiber")) to BackupChange.REPLACES,
            install.copy(modifiedAt = "2020-01-01T00:00:00Z", slug = "old") to BackupChange.UNCHANGED,
        ).forEach { (incoming, change) ->
            assertEquals(change, review(listOf(incoming)).templates.single().change)
        }
    }

    @Test
    fun `the message in use afterwards is the one that is stored`() {
        assertEquals(
            "Installation",
            review(listOf(install.copy(name = "Installation")), wanted = install.id).nameInUseAfterwards,
        )
        assertEquals("Repair", review(listOf(install), wanted = repair.id).nameInUseAfterwards)
        assertEquals("Default", review(listOf(install), wanted = null, inUseId = install.id).nameInUseAfterwards)
        // The backup names one that is nowhere: what is in use stays.
        assertEquals("Repair", review(listOf(install), wanted = "gone", inUseId = repair.id).nameInUseAfterwards)
    }

    @Test
    fun `a message without a required detail is never named as the one in use`() {
        val incomplete = install.copy(content = "Hello {{ customer_name }}")
        val review = review(listOf(incomplete), wanted = install.id, inUseId = repair.id)
        assertEquals("Default", review.nameInUseAfterwards)
    }

    @Test
    fun `a profile line that is too long counts as it is stored`() {
        val long = mine.copy(name = "A".repeat(501))
        val stored = mine.copy(name = "A".repeat(500))
        val backup = FullBackup.create(long, emptyList())

        assertEquals(stored, backup.profileToRestore())
        assertEquals(
            BackupChange.UNCHANGED,
            reviewBackup(backup, RestorableSettings(listOf(builtIn), builtIn.id, stored)).profile,
        )
    }

    @Test
    fun `an emoji at the limit of a profile line is not cut in half`() {
        val backup = FullBackup.create(TechProfile(name = "A".repeat(499) + "\uD83D\uDE00"), emptyList())
        assertEquals("A".repeat(499), backup.profileToRestore()?.name)
        assertEquals("A".repeat(499), TechProfile(name = backup.techProfile.name).toProto().name)
    }

    @Test
    fun `an empty profile never counts`() {
        assertNull(review(emptyList(), profile = TechProfile()).profile)
        assertNull(review(emptyList(), profile = TechProfile(" ", "", " ")).profile)
        assertEquals(BackupChange.UNCHANGED, review(emptyList(), profile = mine).profile)
        assertEquals(BackupChange.REPLACES, review(emptyList(), profile = mine.copy(title = "Lead")).profile)
    }

    private fun review(
        incoming: List<Template>,
        wanted: String? = null,
        inUseId: String = DEFAULT_TEMPLATE_ID,
        profile: TechProfile = mine,
    ) = reviewBackup(
        backup = FullBackup.create(profile, incoming, defaultTemplateId = wanted),
        stored = RestorableSettings(listOf(builtIn, install, repair), inUseId, mine),
    )

    private fun template(
        id: String,
        name: String,
    ) = Template(
        id = id,
        name = name,
        content = "Hi {{ customer_name }}, {{ ssid }}",
        createdAt = "2026-01-01T00:00:00Z",
    )
}
