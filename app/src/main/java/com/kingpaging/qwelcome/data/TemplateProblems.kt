package com.kingpaging.qwelcome.data

import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.util.ResourceProvider

/** Why a template must not go to a customer. Used in the editor, the library, on import and before sending. */
data class TemplateProblems(
    /** Required details that the text does not use. */
    val missing: List<String> = emptyList(),
    /** Pieces such as `{{ pasword }}` that would reach the customer as a gap or as program code. */
    val broken: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = missing.isEmpty() && broken.isEmpty()

    /** Names every piece, so that it can be found in the text. */
    fun describe(resources: ResourceProvider): String =
        listOfNotNull(
            missing.named(resources, R.string.error_template_missing_placeholders) {
                it.removePrefix("{{ ").removeSuffix(" }}")
            },
            broken.named(resources, R.string.error_template_broken_details) { it },
        ).joinToString(". ")

    private fun List<String>.named(
        resources: ResourceProvider,
        messageResId: Int,
        name: (String) -> String,
    ): String? =
        takeIf {
            it.isNotEmpty()
        }?.let { resources.getString(messageResId, it.joinToString(", ", transform = name)) }

    companion object {
        fun of(content: String): TemplateProblems =
            TemplateProblems(
                missing = Template.findMissingPlaceholders(content),
                broken = MessageTemplate.findBrokenPlaceholders(content),
            )
    }
}
