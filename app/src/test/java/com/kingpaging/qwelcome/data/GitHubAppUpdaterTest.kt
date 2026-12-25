package com.kingpaging.qwelcome.data

import android.app.DownloadManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.database.Cursor
import com.google.firebase.crashlytics.FirebaseCrashlytics
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkConstructor
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GitHubAppUpdaterTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun setup() {
        mockkStatic(FirebaseCrashlytics::class)
        val crashlytics = mockk<FirebaseCrashlytics>(relaxed = true)
        every { FirebaseCrashlytics.getInstance() } returns crashlytics
    }

    @After
    fun tearDown() {
        unmockkStatic(FirebaseCrashlytics::class)
    }

    @Test
    fun `computeSha256 matches expected hash`() {
        val updater = createUpdater()
        val tempFile = tempFolder.newFile("qwelcome-updater.txt")
        try {
            tempFile.writeText("hello")

            val sha = updater.computeSha256(tempFile)
            assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", sha)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `hashesMatch returns true when hashes are equal and false when different`() {
        val updater = createUpdater()

        assertTrue(updater.hashesMatch("abc", "ABC"))
        assertFalse(updater.hashesMatch("abc", "def"))
    }

    @Test
    fun `packageNameMatches returns true only for exact package names`() {
        val updater = createUpdater()

        assertTrue(updater.packageNameMatches("com.kingpaging.qwelcome", "com.kingpaging.qwelcome"))
        assertFalse(updater.packageNameMatches("com.kingpaging.qwelcome", "com.example.other"))
    }

    @Test
    fun `genuine update is accepted and kept`() =
        runTest {
            val apk = downloadedApk()

            val result = verifyApk(apk)

            assertEquals(VerificationResult.Success(apk.absolutePath), result)
            assertTrue(apk.exists())
        }

    @Test
    fun `update with another checksum is refused and deleted`() =
        runTest {
            val apk = downloadedApk()

            val result = verifyApk(apk, expectedSha256 = "0".repeat(64))

            assertTrue(result is VerificationResult.Failed)
            assertFalse(apk.exists())
        }

    @Test
    fun `another app is refused and deleted`() =
        runTest {
            val apk = downloadedApk()

            val result = verifyApk(apk, apkPackageName = "com.example.other")

            assertTrue(result is VerificationResult.Failed)
            assertFalse(apk.exists())
        }

    @Test
    fun `update signed with another key is refused and deleted`() =
        runTest {
            val apk = downloadedApk()

            val result = verifyApk(apk, apkKey = signature(2))

            assertTrue(result is VerificationResult.Failed)
            assertFalse(apk.exists())
        }

    @Test
    fun `download from an untrusted address never starts`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val updater = createUpdater(downloadManager)

            listOf("http://github.com/app.apk", "https://evilgithub.com/app.apk").forEach { address ->
                val result = updater.enqueueDownload(updateMetadata(downloadUrl = address))

                assertTrue(address, result is DownloadEnqueueResult.Failed)
            }
            verify(exactly = 0) { downloadManager.enqueue(any()) }
        }

    @Test
    fun `finished download leaves no notification that opens the unchecked file`() =
        runTest {
            val visibility = slot<Int>()
            mockkConstructor(DownloadManager.Request::class)
            try {
                every {
                    anyConstructed<DownloadManager.Request>().setNotificationVisibility(capture(visibility))
                } returns mockk()

                createUpdater().enqueueDownload(updateMetadata())

                assertEquals(DownloadManager.Request.VISIBILITY_VISIBLE, visibility.captured)
            } finally {
                unmockkConstructor(DownloadManager.Request::class)
            }
        }

    @Test
    fun `enqueueDownload returns Started with download id`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val updater = createUpdater(downloadManager = downloadManager)
            val downloadsDir = tempFolder.newFolder("downloads")

            every { downloadManager.enqueue(any()) } returns 42L

            val context = mockk<Context>()
            every { context.applicationContext } returns context
            every { context.packageManager } returns mockk(relaxed = true)
            every { context.packageName } returns "com.kingpaging.qwelcome"
            every { context.getSystemService(Context.DOWNLOAD_SERVICE) } returns downloadManager
            every { context.getExternalFilesDir(any()) } returns downloadsDir

            val testUpdater = GitHubAppUpdater(context, MemoryUpdateDownloadStore())
            val update =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/QWelcome-v3.0.0.apk",
                    releaseNotes = "notes",
                    assetName = "QWelcome-v3.0.0.apk",
                    assetSizeBytes = 1000L,
                    sha256Hex = "a".repeat(64),
                )

            val result = testUpdater.enqueueDownload(update)
            assertTrue(result is DownloadEnqueueResult.Started)
            assertEquals(42L, (result as DownloadEnqueueResult.Started).downloadId)
            verify { downloadManager.enqueue(any()) }
        }

    @Test
    fun `enqueueDownload uses a regular-file destination for blank or dot asset names`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val downloadsDir = tempFolder.newFolder("downloads-invalid-asset-name")
            every { downloadManager.enqueue(any()) } returns 42L
            val updater = createUpdater(downloadManager = downloadManager, externalFilesDir = downloadsDir)

            listOf("", ".").forEach { assetName ->
                val update =
                    UpdateCheckResult.UpdateAvailable(
                        latestVersion = "3.0.0",
                        downloadUrl = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/QWelcome.apk",
                        releaseNotes = "notes",
                        assetName = assetName,
                        assetSizeBytes = 1000L,
                        sha256Hex = "a".repeat(64),
                    )

                val result = updater.enqueueDownload(update) as DownloadEnqueueResult.Started
                val destination = File(result.apkPath)
                assertTrue(destination.name.isNotEmpty())
                assertFalse(destination.name == "." || destination.name == "..")
                assertEquals(File(downloadsDir, "updates"), destination.parentFile)
            }
        }

    @Test
    fun `getDownloadStatus returns InProgress for running download`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val cursor = mockk<Cursor>(relaxed = true)
            every { cursor.moveToFirst() } returns true
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS) } returns 0
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR) } returns 1
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES) } returns 2
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON) } returns 3
            every { cursor.getInt(0) } returns DownloadManager.STATUS_RUNNING
            every { cursor.getLong(1) } returns 500L
            every { cursor.getLong(2) } returns 1000L
            every { cursor.getInt(3) } returns 0
            every { cursor.close() } just io.mockk.Runs
            every { downloadManager.query(any()) } returns cursor

            val updater = createUpdater(downloadManager = downloadManager)
            val status = updater.getDownloadStatus(1L)
            assertTrue(status is DownloadStatus.InProgress)
            assertEquals(500L, (status as DownloadStatus.InProgress).bytesDownloaded)
            assertEquals(1000L, status.totalBytes)
        }

    @Test
    fun `getDownloadStatus returns Failed for failed download`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val cursor = mockk<Cursor>(relaxed = true)
            every { cursor.moveToFirst() } returns true
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS) } returns 0
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR) } returns 1
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES) } returns 2
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON) } returns 3
            every { cursor.getInt(0) } returns DownloadManager.STATUS_FAILED
            every { cursor.getLong(1) } returns 0L
            every { cursor.getLong(2) } returns -1L
            every { cursor.getInt(3) } returns DownloadManager.ERROR_INSUFFICIENT_SPACE
            every { cursor.close() } just io.mockk.Runs
            every { downloadManager.query(any()) } returns cursor

            val updater = createUpdater(downloadManager = downloadManager)
            val status = updater.getDownloadStatus(1L)
            assertTrue(status is DownloadStatus.Failed)
        }

    @Test
    fun `enqueueDownload fails fast when existing destination cannot be deleted`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val downloadsDir = tempFolder.newFolder("downloads-delete-fail")
            val updatesDir = File(downloadsDir, "updates")
            updatesDir.mkdirs()
            val destination = File(updatesDir, "QWelcome-v3.0.0.apk")
            destination.mkdirs()
            File(destination, "nested").writeText("cannot delete non-empty directory")

            val updater = createUpdater(downloadManager = downloadManager, externalFilesDir = downloadsDir)
            val update =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/QWelcome-v3.0.0.apk",
                    releaseNotes = "notes",
                    assetName = "QWelcome-v3.0.0.apk",
                    assetSizeBytes = 1000L,
                    sha256Hex = "a".repeat(64),
                )

            val result = updater.enqueueDownload(update)
            assertTrue(result is DownloadEnqueueResult.Failed)
            assertTrue((result as DownloadEnqueueResult.Failed).message.contains("replace existing"))
            verify(exactly = 0) { downloadManager.enqueue(any()) }
        }

    @Test
    fun `download path tracking is cleared after successful status`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val cursor = mockk<Cursor>(relaxed = true)
            val downloadsDir = tempFolder.newFolder("downloads-success")

            every { downloadManager.enqueue(any()) } returns 7L
            every { downloadManager.query(any()) } returns cursor
            every { cursor.moveToFirst() } returns true
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS) } returns 0
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR) } returns 1
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES) } returns 2
            every { cursor.getInt(0) } returns DownloadManager.STATUS_SUCCESSFUL
            every { cursor.getLong(1) } returns 100L
            every { cursor.getLong(2) } returns 100L
            every { cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI) } returns -1
            every { cursor.close() } just io.mockk.Runs

            val updater = createUpdater(downloadManager = downloadManager, externalFilesDir = downloadsDir)
            val update =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/QWelcome-v3.0.0.apk",
                    releaseNotes = "notes",
                    assetName = "QWelcome-v3.0.0.apk",
                    assetSizeBytes = 1000L,
                    sha256Hex = "a".repeat(64),
                )

            updater.enqueueDownload(update)
            assertEquals(1, updater.trackedDownloadCount())
            val status = updater.getDownloadStatus(7L)
            assertTrue(status is DownloadStatus.Succeeded)
            assertEquals(0, updater.trackedDownloadCount())
        }

    @Test
    fun `download path tracking is cleared after failed status`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val cursor = mockk<Cursor>(relaxed = true)
            val downloadsDir = tempFolder.newFolder("downloads-failed")

            every { downloadManager.enqueue(any()) } returns 11L
            every { downloadManager.query(any()) } returns cursor
            every { cursor.moveToFirst() } returns true
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS) } returns 0
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR) } returns 1
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES) } returns 2
            every { cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON) } returns 3
            every { cursor.getInt(0) } returns DownloadManager.STATUS_FAILED
            every { cursor.getLong(1) } returns 0L
            every { cursor.getLong(2) } returns -1L
            every { cursor.getInt(3) } returns DownloadManager.ERROR_UNKNOWN
            every { cursor.close() } just io.mockk.Runs

            val updater = createUpdater(downloadManager = downloadManager, externalFilesDir = downloadsDir)
            val update =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/QWelcome-v3.0.0.apk",
                    releaseNotes = "notes",
                    assetName = "QWelcome-v3.0.0.apk",
                    assetSizeBytes = 1000L,
                    sha256Hex = "a".repeat(64),
                )

            updater.enqueueDownload(update)
            assertEquals(1, updater.trackedDownloadCount())
            val status = updater.getDownloadStatus(11L)
            assertTrue(status is DownloadStatus.Failed)
            assertEquals(0, updater.trackedDownloadCount())
        }

    @Test
    fun `download path tracking is cleared when download is missing`() =
        runTest {
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            val cursor = mockk<Cursor>(relaxed = true)
            val downloadsDir = tempFolder.newFolder("downloads-missing")

            every { downloadManager.enqueue(any()) } returns 13L
            every { downloadManager.query(any()) } returns cursor
            every { cursor.moveToFirst() } returns false
            every { cursor.close() } just io.mockk.Runs

            val updater = createUpdater(downloadManager = downloadManager, externalFilesDir = downloadsDir)
            val update =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/QWelcome-v3.0.0.apk",
                    releaseNotes = "notes",
                    assetName = "QWelcome-v3.0.0.apk",
                    assetSizeBytes = 1000L,
                    sha256Hex = "a".repeat(64),
                )

            updater.enqueueDownload(update)
            assertEquals(1, updater.trackedDownloadCount())
            val status = updater.getDownloadStatus(13L)
            assertTrue(status is DownloadStatus.Failed)
            assertEquals(0, updater.trackedDownloadCount())
        }

    @Test
    fun `recreated updater restores persisted download and release metadata`() =
        runTest {
            val store = MemoryUpdateDownloadStore()
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            every { downloadManager.enqueue(any()) } returns 42L
            val update = updateMetadata()
            val first = createUpdater(downloadManager, pendingDownloadStore = store)

            val started = first.enqueueDownload(update) as DownloadEnqueueResult.Started
            val recreated = createUpdater(downloadManager, pendingDownloadStore = store)
            val pending = recreated.restorePendingDownload("1.0.0")

            assertEquals(42L, pending?.downloadId)
            assertEquals(started.apkPath, pending?.apkPath)
            assertEquals(update, pending?.update)
            assertEquals(1, recreated.trackedDownloadCount())
        }

    @Test
    fun `installed update is forgotten and its completed download removed`() =
        runTest {
            val store = MemoryUpdateDownloadStore()
            val downloadManager = mockk<DownloadManager>(relaxed = true)
            store.pending = PendingUpdateDownload(42L, "/unused.apk", updateMetadata())
            val updater = createUpdater(downloadManager, pendingDownloadStore = store)

            assertEquals(null, updater.restorePendingDownload("3.0.0"))
            assertEquals(null, store.pending)
            verify { downloadManager.remove(42L) }
        }

    @Test
    fun `pruning removes only old unprotected APKs`() {
        val downloads = tempFolder.newFolder("retention")
        val updates = File(downloads, "updates").apply { mkdirs() }
        val old = oldFile(updates, "old.apk")
        val active = oldFile(updates, "active.apk")
        val recent = File(updates, "recent.apk").apply { writeText("recent") }
        val other = oldFile(updates, "notes.txt")
        val directory =
            File(updates, "nested.apk").apply {
                mkdirs()
                setLastModified(1L)
            }
        val updater = createUpdater(externalFilesDir = downloads)

        updater.pruneOldApks(active.absolutePath)

        assertFalse(old.exists())
        assertTrue(active.exists())
        assertTrue(recent.exists())
        assertTrue(other.exists())
        assertTrue(directory.exists())
    }

    private fun oldFile(
        directory: File,
        name: String,
    ): File =
        File(directory, name).apply {
            writeText("old")
            setLastModified(1L)
        }

    private fun downloadedApk(): File = tempFolder.newFile("update.apk").apply { writeText("made-up update") }

    /** Checks [apk] as an update for this app, which is installed with key 1. */
    @Suppress("DEPRECATION")
    private suspend fun verifyApk(
        apk: File,
        expectedSha256: String? = null,
        apkPackageName: String = PACKAGE_NAME,
        apkKey: Signature = signature(1),
    ): VerificationResult {
        val packageManager = mockk<PackageManager>()
        every { packageManager.getPackageInfo(PACKAGE_NAME, any<Int>()) } returns
            packageInfo(PACKAGE_NAME, signature(1))
        every { packageManager.getPackageArchiveInfo(apk.absolutePath, any<Int>()) } returns
            packageInfo(apkPackageName, apkKey)
        val updater = createUpdater(packageManager = packageManager)

        return updater.verifyDownloadedApk(
            apk.absolutePath,
            updateMetadata(sha256Hex = expectedSha256 ?: updater.computeSha256(apk)),
        )
    }

    @Suppress("DEPRECATION")
    private fun packageInfo(
        name: String,
        key: Signature,
    ) = PackageInfo().apply {
        packageName = name
        signatures = arrayOf(key)
    }

    private fun signature(key: Int): Signature =
        mockk {
            every { toByteArray() } returns byteArrayOf(key.toByte())
        }

    private fun updateMetadata(
        downloadUrl: String = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/QWelcome.apk",
        sha256Hex: String = "a".repeat(64),
    ) = UpdateCheckResult.UpdateAvailable(
        latestVersion = "3.0.0",
        downloadUrl = downloadUrl,
        releaseNotes = "notes",
        assetName = "QWelcome.apk",
        assetSizeBytes = 1000L,
        sha256Hex = sha256Hex,
    )

    private fun createUpdater(
        downloadManager: DownloadManager? = null,
        externalFilesDir: File? = tempFolder.root,
        pendingDownloadStore: UpdateDownloadStore = MemoryUpdateDownloadStore(),
        packageManager: PackageManager = mockk(relaxed = true),
    ): GitHubAppUpdater {
        val context = mockk<Context>()
        val dm = downloadManager ?: mockk<DownloadManager>(relaxed = true)

        every { context.applicationContext } returns context
        every { context.packageManager } returns packageManager
        every { context.packageName } returns PACKAGE_NAME
        every { context.getSystemService(Context.DOWNLOAD_SERVICE) } returns dm
        every { context.getExternalFilesDir(any()) } returns externalFilesDir

        return GitHubAppUpdater(context, pendingDownloadStore)
    }

    private companion object {
        const val PACKAGE_NAME = "com.kingpaging.qwelcome"
    }
}
