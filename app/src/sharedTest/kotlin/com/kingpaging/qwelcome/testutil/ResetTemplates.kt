package com.kingpaging.qwelcome.testutil

import android.content.Context
import com.kingpaging.qwelcome.data.protoDataStore

/** Leaves only the built-in template, and that one in use. */
suspend fun Context.resetTemplates() {
    protoDataStore.updateData { settings ->
        settings
            .toBuilder()
            .clearTemplates()
            .clearTemplateLastUsedEpochMillis()
            .clearActiveTemplateId()
            .build()
    }
}
