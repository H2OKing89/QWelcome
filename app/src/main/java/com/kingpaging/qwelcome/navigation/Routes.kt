package com.kingpaging.qwelcome.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation routes for Jetpack Navigation Compose.
 * Using Kotlin serialization for type-safe argument passing.
 */
object Routes {
    /** Main customer intake form screen */
    @Serializable
    object Main

    /** Settings screen */
    @Serializable
    object Settings

    /** Export templates/backup screen */
    @Serializable
    object Export

    /** Import templates/backup screen */
    @Serializable
    object Import

    /** Template list screen */
    @Serializable
    object TemplateList

    /** Templates that somebody shared, from the clipboard or from a file that is picked. */
    @Serializable
    data class AddTemplates(
        val fromClipboard: Boolean,
    )

    /** Full-screen template editor for an existing template or [NEW_TEMPLATE_ID]. */
    @Serializable
    data class TemplateEditor(
        val templateId: String,
    )
}
