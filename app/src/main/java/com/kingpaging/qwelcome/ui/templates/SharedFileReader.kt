package com.kingpaging.qwelcome.ui.templates

import android.content.ContentResolver
import android.net.Uri
import com.kingpaging.qwelcome.data.MAX_SHARED_LENGTH
import com.kingpaging.qwelcome.viewmodel.templates.SharedTextTooBigException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Reads a file of shared templates, never more than fits; null when it cannot be opened. */
internal suspend fun readSharedFile(
    resolver: ContentResolver,
    uri: Uri,
): String? =
    withContext(Dispatchers.IO) {
        resolver.openInputStream(uri)?.use { input ->
            val text = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                text.write(buffer, 0, count)
                if (text.size() > MAX_SHARED_LENGTH) throw SharedTextTooBigException()
            }
            text.toString(Charsets.UTF_8.name())
        }
    }
