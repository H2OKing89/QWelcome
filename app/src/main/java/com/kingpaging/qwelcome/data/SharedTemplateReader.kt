package com.kingpaging.qwelcome.data

import kotlinx.serialization.json.Json

internal const val MAX_SHARED_LENGTH = 1024 * 1024

private val EXPORT_START = Regex("\\{[${MessageTemplate.SPACES}\r\n]*[\"\u201C\u201D]")
private val EXPORT_WORDS =
    listOf("schemaVersion", ExportKind.TEMPLATE_PACK, ExportKind.FULL_BACKUP, "techProfile", "templates")

/** What a pasted text or a file holds. Nothing is stored yet. */
sealed interface SharedRead {
    data class Templates(
        val templates: List<Template>,
        val fromFullBackup: Boolean = false,
        val fromNewerApp: Boolean = false,
        /** True when the title line was missing, so all of the text became the message. */
        val isUntitled: Boolean = false,
        /** IDs of those whose last line is missing. */
        val cutOffIds: Set<String> = emptySet(),
    ) : SharedRead

    enum class Unusable : SharedRead { NOT_FOUND, DAMAGED, NEWER, TOO_BIG }
}

/** Finds the templates in a chat text or in an export of any version, also when words stand around it. */
internal class SharedTemplateReader(
    private val json: Json,
    private val nameIfMissing: String,
) {
    fun read(text: String): SharedRead =
        when {
            text.length > MAX_SHARED_LENGTH -> SharedRead.Unusable.TOO_BIG
            else -> exportIn(text)?.let(::readExport) ?: readMessage(text)
        }

    /**
     * The export in [text], if there is one. Its brace is followed by a quoted name, a detail's by another
     * brace. After the title line everything belongs to the message, whatever words it uses.
     */
    private fun exportIn(text: String): String? {
        val start = EXPORT_START.find(text)?.range?.first ?: return null
        val export = text.substring(start)
        return export
            .takeIf { EXPORT_WORDS.any(it::contains) && !TemplateText.hasTitle(text.substring(0, start)) }
            ?.fromFirstToLastBrace()
    }

    @Suppress("ReturnCount")
    private fun readMessage(text: String): SharedRead {
        val found = TemplateText.read(text)
        if (found.isEmpty()) return SharedRead.Unusable.NOT_FOUND
        val templates = clean(found.map { Template(name = it.name.orEmpty(), content = it.content) })
        if (templates !is SharedRead.Templates) return templates
        return templates.copy(
            isUntitled = found.first().name == null,
            cutOffIds =
                found
                    .zip(templates.templates)
                    .filterNot { (text, _) -> text.isComplete }
                    .map { (_, template) -> template.id }
                    .toSet(),
        )
    }

    @Suppress("ReturnCount")
    private fun readExport(text: String): SharedRead {
        val metadata = decode<ExportMetadata>(text) ?: return SharedRead.Unusable.DAMAGED
        val isNewer = metadata.schemaVersion > EXPORT_SCHEMA_VERSION
        val isBackup = metadata.kind == ExportKind.FULL_BACKUP
        val templates =
            when (metadata.kind) {
                ExportKind.TEMPLATE_PACK -> decode<TemplatePack>(text)?.templates
                ExportKind.FULL_BACKUP -> decode<FullBackup>(text)?.templates
                else -> null
            } ?: return if (isNewer) SharedRead.Unusable.NEWER else SharedRead.Unusable.DAMAGED
        if (templates.isEmpty()) return SharedRead.Unusable.NOT_FOUND
        val cleaned = clean(templates)
        return if (cleaned is SharedRead.Templates) {
            cleaned.copy(
                fromFullBackup = isBackup,
                fromNewerApp = isNewer,
            )
        } else {
            cleaned
        }
    }

    private fun clean(templates: List<Template>): SharedRead =
        if (templates.size > MAX_SHARED_TEMPLATES || templates.any { it.content.length > MAX_SHARED_CONTENT_LENGTH }) {
            SharedRead.Unusable.TOO_BIG
        } else {
            cleanSharedTemplates(templates, nameIfMissing)?.let(SharedRead::Templates) ?: SharedRead.Unusable.DAMAGED
        }

    /** Some chat apps turn the spaces of the indent into non-breaking ones, which JSON does not allow. */
    private inline fun <reified T> decode(text: String): T? =
        tryDecode<T>(text) ?: tryDecode<T>(text.replace('\u00A0', ' '))

    // The exception quotes the text, which may be a customer message: never log or show it.
    private inline fun <reified T> tryDecode(text: String): T? =
        try {
            json.decodeFromString<T>(text)
        } catch (_: IllegalArgumentException) {
            null
        }
}

/** From the first brace to the last, so that a name in front or a signature behind does no harm. */
internal fun String.fromFirstToLastBrace(): String = "{" + substringAfter('{', "").substringBeforeLast('}', "") + "}"
