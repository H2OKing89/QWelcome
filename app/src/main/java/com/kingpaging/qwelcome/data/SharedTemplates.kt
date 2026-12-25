package com.kingpaging.qwelcome.data

import java.util.UUID

internal const val MAX_SHARED_TEMPLATES = 200
internal const val MAX_SHARED_CONTENT_LENGTH = 10_000
private val WELL_FORMED_ID = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
private val NUMBER_AT_END = Regex(" \\([0-9]+\\)$")

/** What happens to one shared template. Nothing here is ever lost unasked. */
sealed interface SharedOutcome {
    val incoming: Template

    /** What has to be written; null when nothing has to. */
    val toStore: Template?

    /** [stored] is added; its name differs from the shared one when that name is taken. */
    data class Added(
        override val incoming: Template,
        val stored: Template,
    ) : SharedOutcome {
        override val toStore get() = stored
    }

    data class AlreadyThere(
        override val incoming: Template,
        val mine: Template,
    ) : SharedOutcome {
        override val toStore get() = null
    }

    /** Another text under the same hidden ID or the same name. [stored] is what is written. */
    data class Changed(
        override val incoming: Template,
        val mine: Template,
        val stored: Template,
        val replacesMine: Boolean,
        val canReplace: Boolean,
    ) : SharedOutcome {
        override val toStore get() = stored
    }
}

/** All that travels with a shared template. Tags, dates and the old name in `slug` are nobody else's business. */
internal fun Template.forSharing(): Template = Template(id = id, name = name, content = content)

/**
 * Templates from outside, as Hello would store them; null when one of them has no text. Of the file only name,
 * text and hidden ID count, and an ID that Hello did not make itself is replaced.
 */
internal fun cleanSharedTemplates(
    templates: List<Template>,
    nameIfMissing: String,
): List<Template>? {
    val ids = mutableSetOf<String>()
    return templates
        .map {
            val name = TemplateText.cleanName(it.name)
            Template(
                id = it.id.takeIf { id -> WELL_FORMED_ID.matches(id) && ids.add(id) } ?: UUID.randomUUID().toString(),
                name = if (TemplateText.nameKey(name).isEmpty()) nameIfMissing else name,
                content = TemplateText.clean(it.content).trim('\n'),
            )
        }.takeIf { cleaned -> cleaned.none { TemplateText.comparable(it.content).isEmpty() } }
}

/**
 * Compares [incoming], already cleaned, with [mine], the built-in message included, and says what would be stored.
 * The review page and the storage transaction both use it, so the page shows what is written.
 *
 * @param replace for each shared ID the own template, as it was shown, that the person chose to replace. One that
 * has changed since is kept.
 */
internal fun planSharedTemplates(
    incoming: List<Template>,
    mine: List<Template>,
    inUseId: String,
    replace: Map<String, Template> = emptyMap(),
): List<SharedOutcome> {
    // Two of mine can have the same text, so replacing one of them leaves the other.
    val byText = mine.groupBy { TemplateText.comparable(it.content) }.toMutableMap()
    val takenNames = mine.mapTo(mutableSetOf()) { TemplateText.nameKey(it.name) }
    val finder = OwnVersionFinder(incoming, mine, inUseId)
    val outcomes =
        incoming
            .map { it to TemplateText.comparable(it.content) }
            .distinctBy { (_, text) -> text }
            .map { (template, text) ->
                byText[text]?.lastOrNull()?.let { return@map SharedOutcome.AlreadyThere(template, it) }
                val match = finder.find(template)
                val canReplace =
                    match != null && finder.claim(match, template) && TemplateProblems.of(template.content).isEmpty
                if (match != null && canReplace && replace[template.id] == match) {
                    val replacedText = TemplateText.comparable(match.content)
                    byText[replacedText] = byText[replacedText].orEmpty() - match
                    val stored = match.copy(content = template.content, modifiedAt = template.modifiedAt)
                    return@map SharedOutcome.Changed(template, match, stored, replacesMine = true, canReplace = true)
                }
                val name = freeTemplateName(template.name, takenNames) { " ($it)" }
                takenNames += TemplateText.nameKey(name)
                if (match == null) {
                    SharedOutcome.Added(template, template.copy(name = name))
                } else {
                    val stored = template.copy(id = UUID.randomUUID().toString(), name = name)
                    SharedOutcome.Changed(template, match, stored, replacesMine = false, canReplace)
                }
            }
    // A text that seemed to be there is gone when another one replaces the only template that had it.
    val replacedIds =
        outcomes
            .filter {
                it is SharedOutcome.Changed && it.replacesMine
            }.mapNotNull { it.toStore?.id }
            .toSet()
    return outcomes.map { outcome ->
        if (outcome !is SharedOutcome.AlreadyThere || outcome.mine.id !in replacedIds) return@map outcome
        byText[
            TemplateText.comparable(
                outcome.incoming.content,
            ),
        ]?.lastOrNull()?.let { return@map outcome.copy(mine = it) }
        val name = freeTemplateName(outcome.incoming.name, takenNames) { " ($it)" }
        takenNames += TemplateText.nameKey(name)
        val stored = outcome.incoming.copy(id = UUID.randomUUID().toString(), name = name)
        SharedOutcome.Added(outcome.incoming, stored)
    }
}

/** Finds the own template that a shared one is another version of. */
private class OwnVersionFinder(
    incoming: List<Template>,
    mine: List<Template>,
    inUseId: String,
) {
    private val byId = mine.filter { it.id != DEFAULT_TEMPLATE_ID }.associateBy { it.id }

    // An own template whose ID is in the file belongs to that one, not to another with the same name.
    private val withoutId = byId - incoming.map { it.id }.toSet()
    private val byName = withoutId.values.groupBy { TemplateText.nameKey(it.name) }
    private val inUse = withoutId[inUseId]
    private val claimed = mutableSetOf<String>()

    fun find(template: Template): Template? {
        val sameId = byId[template.id]
        // After "Keep both" customers get "X (2)", so the next version of X is meant for that one.
        val series = seriesOf((sameId ?: template).name)
        return inUse?.takeIf { seriesOf(it.name) == series }
            ?: sameId
            ?: byName[TemplateText.nameKey(template.name)]?.first()
    }

    /** True when [mine] may be replaced: it can be told apart by its name or ID, and no other one wants it. */
    fun claim(
        mine: Template,
        template: Template,
    ): Boolean =
        (mine.id == template.id || byName.getValue(TemplateText.nameKey(mine.name)).size == 1) && claimed.add(mine.id)

    private fun seriesOf(name: String) = TemplateText.nameKey(name).replace(NUMBER_AT_END, "")
}

/** [name], or the first of "name (2)", "name (3)" that is free. Never longer than the limit, never half an emoji. */
internal fun freeTemplateName(
    name: String,
    takenKeys: Set<String>,
    suffix: (Int) -> String,
): String {
    val whole = TemplateText.cleanName(name)
    if (TemplateText.nameKey(whole) !in takenKeys) return whole
    val base = whole.replace(NUMBER_AT_END, "")
    return generateSequence(2) { it + 1 }
        .map { number ->
            val end = suffix(number)
            base.takeCodePoints(MAX_TEMPLATE_NAME_LENGTH - end.length).trim() + end
        }.first { TemplateText.nameKey(it) !in takenKeys }
}

internal fun String.takeCodePoints(max: Int = MAX_TEMPLATE_NAME_LENGTH): String =
    if (codePointCount(0, length) <= max) this else substring(0, offsetByCodePoints(0, max)).trim()
