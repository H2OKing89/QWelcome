package com.kingpaging.qwelcome.data

import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.InputStream

/**
 * Lets the phone's own Android read real APK files, because its versions differ in how they read
 * certificates. Run it on Android 9 or 10 as well as on a new phone.
 */
@RunWith(AndroidJUnit4::class)
class GitHubAppUpdaterInstrumentedTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val updater = GitHubAppUpdater(context)

    @Test
    fun ownApk_isAcceptedAsUpdateAndKept() =
        runBlocking {
            val apk = download(File(context.applicationInfo.sourceDir).inputStream())

            val result = updater.verifyDownloadedApk(apk.absolutePath, updateFor(apk))

            assertEquals(VerificationResult.Success(apk.absolutePath), result)
            assertTrue(apk.exists())
        }

    /**
     * The file is an empty app with the ID of the debug build, made with `aapt2 link` and signed by
     * `apksigner` with a key that was thrown away.
     */
    @Test
    fun apkWithTheSameIdButAnotherKey_isRefusedAndDeleted() =
        runBlocking {
            val testAssets = InstrumentationRegistry.getInstrumentation().context.assets
            val apk = download(testAssets.open("update-with-another-key.apk"))

            val result = updater.verifyDownloadedApk(apk.absolutePath, updateFor(apk))

            assertEquals(VerificationResult.Failed("Signature verification failed"), result)
            assertFalse(apk.exists())
        }

    @Test
    fun installer_opensInItsOwnTaskAndShowsItsResult() {
        val updates = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "updates")
        updates.mkdirs()
        val apk = File.createTempFile("test", ".apk", updates)
        try {
            val intent = requireNotNull(updater.createInstallIntent(apk.absolutePath))

            assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
            assertFalse(intent.hasExtra(Intent.EXTRA_RETURN_RESULT))
        } finally {
            apk.delete()
        }
    }

    private fun download(content: InputStream): File =
        folder.newFile("update.apk").apply {
            content.use { input -> outputStream().use { input.copyTo(it) } }
        }

    private fun updateFor(apk: File) =
        UpdateCheckResult.UpdateAvailable(
            latestVersion = "3.0.0",
            downloadUrl = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/app.apk",
            releaseNotes = "notes",
            assetName = "app.apk",
            assetSizeBytes = apk.length(),
            sha256Hex = updater.computeSha256(apk),
        )
}
