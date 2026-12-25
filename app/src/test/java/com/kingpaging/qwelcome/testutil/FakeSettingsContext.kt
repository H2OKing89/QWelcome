package com.kingpaging.qwelcome.testutil

import android.content.Context
import com.kingpaging.qwelcome.R
import io.mockk.every
import io.mockk.mockk
import java.io.File

/** Knows only what the settings need from Android: a folder and the text of the built-in template. */
internal fun fakeSettingsContext(filesDir: File): Context =
    mockk<Context>().also { context ->
        every { context.applicationContext } returns context
        every { context.filesDir } returns filesDir
        every { context.getString(R.string.welcome_template) } returns "Hello {{ customer_name }}, use {{ ssid }}."
    }
