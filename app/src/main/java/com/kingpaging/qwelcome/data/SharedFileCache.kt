package com.kingpaging.qwelcome.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.Normalizer
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

private const val MAX_FILE_NAME_LENGTH = 40
private val FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")
private val ACCENTS = Regex("\\p{Mn}")
private val NOT_FOR_FILE_NAMES = Regex("[^A-Za-z0-9]+")

/** Files on their way to another app. Each has its own folder, so two with one name never meet. */
internal class SharedFileCache(
    private val directory: File,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    fun write(
        name: String,
        content: String,
    ): File {
        pruneExpired()
        val folder = File(directory, UUID.randomUUID().toString())
        if (!folder.mkdirs()) throw IOException("Could not create a folder for a shared file")
        val file = File(folder, name)
        file.writeText(content)
        // Last, because the new file sets the date of its folder.
        folder.setLastModified(nowMillis())
        return file
    }

    /** The app that received a file may read it a little later, so it stays for a day. */
    fun pruneExpired() {
        val cutoff = nowMillis() - QrCodeShareCache.SHARE_RETENTION_MILLIS
        directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
    }
}

/** Hands a text to other apps as a file that only the chosen app may read. */
class SharedFiles(
    private val context: Context,
) {
    private val cache by lazy { SharedFileCache(File(context.cacheDir, "shared_files")) }

    suspend fun write(
        name: String,
        content: String,
    ): Uri =
        withContext(Dispatchers.IO) {
            FileProvider.getUriForFile(context, "${context.packageName}.provider", cache.write(name, content))
        }

    suspend fun pruneExpired() = withContext(Dispatchers.IO) { cache.pruneExpired() }
}

internal fun backupFileName(now: LocalDateTime = LocalDateTime.now()): String =
    "Hello-by-QKing-backup_${now.format(FILE_TIME)}.json"

/** A name that every mail and files app keeps as it is. */
internal fun templateFileName(
    templateNames: List<String>,
    now: LocalDateTime = LocalDateTime.now(),
): String {
    val time = now.format(FILE_TIME)
    val name = templateNames.singleOrNull() ?: return "Hello-by-QKing-templates_$time.json"
    val plain =
        Normalizer
            .normalize(name, Normalizer.Form.NFD)
            .replace(ACCENTS, "")
            .replace(NOT_FOR_FILE_NAMES, "-")
            .trim('-')
            .take(MAX_FILE_NAME_LENGTH)
            .trim('-')
    return "Hello-by-QKing-template_${plain.ifEmpty { time }}.json"
}
