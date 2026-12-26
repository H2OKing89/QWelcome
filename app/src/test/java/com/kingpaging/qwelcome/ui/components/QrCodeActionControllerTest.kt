package com.kingpaging.qwelcome.ui.components

import android.content.Context
import android.database.sqlite.SQLiteFullException
import android.widget.Toast
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.WifiQrImageRequest
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** What the technician is told about the sign, whatever happens to the sheet or the gallery meanwhile. */
@OptIn(ExperimentalCoroutinesApi::class)
class QrCodeActionControllerTest {
    private val request = WifiQrImageRequest(ssid = "Example-Home-5G", password = "fiber-demo-2026")
    private val imageService = mockk<QrCodeImageService>()
    private val app = mockk<Context>(relaxed = true)
    private val activity = mockk<Context>(relaxed = true) { every { applicationContext } returns app }
    private val toast = mockk<Toast>(relaxed = true)
    private val messages = mutableListOf<Int>()
    private val haptic = FakeHapticFeedback()

    @Before
    fun setUp() {
        mockkStatic(Toast::class)
        // Only the app itself is sure to be there when a save ends.
        every { Toast.makeText(app, any<Int>(), any()) } answers {
            messages += secondArg<Int>()
            toast
        }
    }

    @After
    fun tearDown() {
        unmockkStatic(Toast::class)
    }

    @Test
    fun `closing the sheet right after Save still shows saved exactly once`() =
        runTest {
            val writing = CompletableDeferred<Unit>()
            coEvery { imageService.saveToGallery(request) } coAnswers { writing.await() }
            val sheet = openSheet()

            controller(sheet).save(request)
            sheet.cancel()
            writing.complete(Unit)
            advanceUntilIdle()

            assertShown(R.string.toast_qr_saved)
        }

    @Test
    fun `a save that fails after the sheet was closed is reported too`() =
        runTest {
            val writing = CompletableDeferred<Unit>()
            coEvery { imageService.saveToGallery(request) } coAnswers { writing.await() }
            val sheet = openSheet()

            controller(sheet).save(request)
            sheet.cancel()
            writing.completeExceptionally(IOException("No space left on device"))
            advanceUntilIdle()

            assertShown(R.string.toast_qr_save_failed)
        }

    @Test
    fun `an unusual error from the gallery shows the message and leaves the app open`() =
        runTest {
            for (error in listOf(SQLiteFullException(), UnsupportedOperationException())) {
                coEvery { imageService.saveToGallery(request) } throws error

                controller(openSheet()).save(request)
                advanceUntilIdle()
            }

            assertShown(R.string.toast_qr_save_failed, R.string.toast_qr_save_failed)
        }

    @Test
    fun `a gallery that refuses the picture is named as missing permission`() =
        runTest {
            coEvery { imageService.saveToGallery(request) } throws SecurityException()

            controller(openSheet()).save(request)
            advanceUntilIdle()

            assertShown(R.string.toast_permission_denied)
        }

    @Test
    fun `a second tap during a save stores no second picture`() =
        runTest {
            val writing = CompletableDeferred<Unit>()
            coEvery { imageService.saveToGallery(request) } coAnswers { writing.await() }
            val controller = controller(openSheet())

            repeat(2) { controller.save(request) }
            writing.complete(Unit)
            advanceUntilIdle()

            coVerify(exactly = 1) { imageService.saveToGallery(request) }
            assertShown(R.string.toast_qr_saved)
        }

    @Test
    fun `closing the sheet ends sharing without a message`() =
        runTest {
            coEvery { imageService.prepareShare(request) } coAnswers { awaitCancellation() }
            val sheet = openSheet()

            controller(sheet).share(request)
            runCurrent()
            sheet.cancel()
            advanceUntilIdle()

            assertShown()
        }

    /** Closing the sheet or turning the phone cancels this scope. */
    private fun TestScope.openSheet() = CoroutineScope(StandardTestDispatcher(testScheduler))

    private fun controller(sheet: CoroutineScope) = QrCodeActionController(activity, imageService, sheet, haptic)

    private fun assertShown(vararg expected: Int) {
        assertEquals(expected.toList(), messages)
        val buzzes =
            expected.map {
                if (it == R.string.toast_qr_saved) HapticFeedbackType.Confirm else HapticFeedbackType.Reject
            }
        assertEquals("one buzz for each message", buzzes, haptic.buzzes)
        verify(exactly = expected.size) { toast.show() }
    }
}
