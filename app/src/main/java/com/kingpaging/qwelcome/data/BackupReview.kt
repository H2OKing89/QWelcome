package com.kingpaging.qwelcome.data

enum class BackupChange { REPLACES, NEW, UNCHANGED }

/** One template of a backup and what restoring it does to the stored ones. */
data class BackupTemplate(
    val template: Template,
    val change: BackupChange,
    /** The stored version that was compared, null for a new template. */
    val mine: Template? = null,
    /** True when customers get the stored version of it now. */
    val isInUse: Boolean = false,
)

/** What a restore will do, for the review page. The rules are those of [SettingsStore.restoreFullBackup]. */
data class BackupReview(
    /** Replaced ones first, because those are the ones to look at. */
    val templates: List<BackupTemplate> = emptyList(),
    /** Null when the backup has an empty profile. Yours then stays. */
    val profile: BackupChange? = null,
    /** The stored profile that was compared. */
    val myProfile: TechProfile = TechProfile(),
    val nameInUseAfterwards: String = "",
)

/** Everything a restore can change, read in one go. */
data class RestorableSettings(
    /** The built-in message included. */
    val templates: List<Template>,
    val inUseId: String,
    val profile: TechProfile,
)

internal fun reviewBackup(
    backup: FullBackup,
    stored: RestorableSettings,
): BackupReview {
    val inUseId = stored.inUseId
    val storedById = stored.templates.associateBy { it.id }
    val templates =
        backup.templates.map { template ->
            val mine = storedById[template.id]
            BackupTemplate(
                template = template,
                change =
                    when {
                        mine == null -> BackupChange.NEW
                        mine.isSameAs(template) -> BackupChange.UNCHANGED
                        else -> BackupChange.REPLACES
                    },
                mine = mine,
                isInUse = mine != null && mine.id == inUseId,
            )
        }
    val afterwards = storedById + backup.templates.associateBy { it.id }
    val requested = afterwards[backup.defaults.defaultTemplateId ?: DEFAULT_TEMPLATE_ID]
    val inUseAfterwards =
        when {
            requested == null -> afterwards[inUseId]
            requested.canBeRestoredAsInUse() -> requested
            else -> afterwards[DEFAULT_TEMPLATE_ID]
        }
    return BackupReview(
        templates = templates.sortedBy { it.change },
        profile =
            backup.profileToRestore()?.let {
                if (it == stored.profile) BackupChange.UNCHANGED else BackupChange.REPLACES
            },
        myProfile = stored.profile,
        nameInUseAfterwards = inUseAfterwards?.name.orEmpty(),
    )
}

/** Null for an empty profile: a backup from before it was filled in must not wipe the one of today. */
internal fun FullBackup.profileToRestore(): TechProfile? =
    TechProfile(name = techProfile.name, title = techProfile.title, dept = techProfile.dept)
        .cutToStoredLength()
        .takeUnless { it.name.isBlank() && it.title.isBlank() && it.dept.isBlank() }

/** Dates and the old name in `slug` do not count: nobody sees them. */
private fun Template.isSameAs(other: Template) = name == other.name && content == other.content && tags == other.tags
