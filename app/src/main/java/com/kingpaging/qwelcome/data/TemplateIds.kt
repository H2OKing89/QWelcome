package com.kingpaging.qwelcome.data

/**
 * Marker ID for new templates being created (not yet persisted).
 * Uses a dedicated sentinel value that cannot collide with real UUIDs.
 */
const val NEW_TEMPLATE_ID = "__new__"

/** Counted in whole characters, so that an emoji is never cut in half. */
internal const val MAX_TEMPLATE_NAME_LENGTH = 50
