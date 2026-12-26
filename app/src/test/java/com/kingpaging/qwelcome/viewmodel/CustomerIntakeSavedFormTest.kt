package com.kingpaging.qwelcome.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.ui.IntakeField
import com.kingpaging.qwelcome.util.TimeProvider
import com.kingpaging.qwelcome.util.WifiQrGenerator
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val ONE_MINUTE_MILLIS = 60_000L
private const val PRIVACY_LIMIT_MILLIS = 10 * ONE_MINUTE_MILLIS
private const val OPEN_QR_LIMIT_MILLIS = 30 * ONE_MINUTE_MILLIS

/** What the form holds after Android closed the app in the background, and what the privacy limit takes away. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerIntakeSavedFormTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val template =
        Template(id = "welcome", name = "Welcome", content = "Hello {{ customer_name }}, {{ ssid }}")
    private val store = mockk<SettingsStore> { every { activeTemplateFlow } returns flowOf(template) }
    private val clock = FakeTimeProvider(2 * PRIVACY_LIMIT_MILLIS)
    private var savedState = SavedStateHandle()
    private var vm = startApp()

    @Test
    fun `a half-filled form comes back as it was`() {
        fillForm()
        vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.WPA3_SAE)
        vm.onHiddenNetworkChanged(true)
        val before = vm.uiState.value
        clock.advanceBy(PRIVACY_LIMIT_MILLIS - 1)

        reopenAfterAndroidClosedTheApp()

        assertEquals(before, vm.uiState.value)
        assertEquals("sunny-lake-42", vm.uiState.value.password)
    }

    @Test
    fun `unfinished values are pointed out again`() {
        vm.onCustomerPhoneChanged("312")
        vm.onSsidChanged("A".repeat(33))
        vm.onPasswordChanged("short")
        // Android takes the cursor out of the form before it closes the app.
        IntakeField.entries.forEach(vm::onFieldLeft)
        val before = vm.uiState.value

        reopenAfterAndroidClosedTheApp()

        assertEquals(before, vm.uiState.value)
        assertNotNull(vm.uiState.value.customerPhoneError)
        assertNotNull(vm.uiState.value.ssidError)
        assertNotNull(vm.uiState.value.passwordError)
    }

    @Test
    fun `an open network comes back without an error for the password set aside`() {
        vm.onSsidChanged("Example-Guest")
        vm.onPasswordChanged("short")
        vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.OPEN)
        vm.onFieldLeft(IntakeField.PASSWORD)
        val before = vm.uiState.value
        assertNull(before.passwordError)

        reopenAfterAndroidClosedTheApp()

        assertEquals(before, vm.uiState.value)
        assertNull(vm.uiState.value.passwordError)
    }

    @Test
    fun `an open QR code is closed when the form comes back`() {
        fillForm()
        vm.setShowQrSheet(true)
        val before = vm.uiState.value
        assertTrue(before.showQrSheet)

        reopenAfterAndroidClosedTheApp()

        assertEquals(before.copy(showQrSheet = false), vm.uiState.value)
    }

    @Test
    fun `a password hidden just before leaving is still hidden`() {
        fillForm()
        vm.onPasswordVisibilityToggled()

        reopenAfterAndroidClosedTheApp()

        assertEquals("sunny-lake-42", vm.uiState.value.password)
        assertFalse(vm.uiState.value.isPasswordVisible)
    }

    @Test
    fun `a security type chosen last is saved too`() {
        vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.WPA3_SAE)

        reopenAfterAndroidClosedTheApp()

        assertEquals(WifiQrGenerator.SecurityType.WPA3_SAE, vm.uiState.value.securityType)
    }

    @Test
    fun `coming back does not start the ten minutes again`() {
        fillForm()
        clock.advanceBy(6 * ONE_MINUTE_MILLIS)
        reopenAfterAndroidClosedTheApp()
        assertEquals("HomeNet", vm.uiState.value.ssid)

        clock.advanceBy(4 * ONE_MINUTE_MILLIS)
        reopenAfterAndroidClosedTheApp()

        assertFormIsEmptyAndSaysWhy()
    }

    @Test
    fun `restored details leave by themselves when the rest of the ten minutes is over`() =
        runTest {
            val testClock = virtualClock()
            vm = startApp(testClock, withTimer = true)
            fillForm()
            advanceTimeBy(PRIVACY_LIMIT_MILLIS - ONE_MINUTE_MILLIS)
            reopenAfterAndroidClosedTheApp(testClock, withTimer = true)

            advanceTimeBy(ONE_MINUTE_MILLIS - 1)
            assertEquals("HomeNet", vm.uiState.value.ssid)

            advanceTimeBy(2)
            assertFormIsEmptyAndSaysWhy()
        }

    @Test
    fun `typed details leave by themselves while the app stays in front`() =
        runTest {
            vm = startApp(virtualClock(), withTimer = true)
            fillForm()

            advanceTimeBy(PRIVACY_LIMIT_MILLIS - 1)
            assertEquals("HomeNet", vm.uiState.value.ssid)

            advanceTimeBy(2)
            assertFormIsEmptyAndSaysWhy()
        }

    @Test
    fun `typed details also leave while another app is in front`() =
        runTest {
            vm = startApp(virtualClock(), withTimer = true)
            fillForm()
            vm.onPause()

            advanceTimeBy(PRIVACY_LIMIT_MILLIS + 1)

            assertFormIsEmptyAndSaysWhy()
        }

    @Test
    fun `sending starts the ten minutes again`() {
        fillForm()
        clock.advanceBy(9 * ONE_MINUTE_MILLIS)
        vm.onSmsClicked(FakeNavigator())
        clock.advanceBy(9 * ONE_MINUTE_MILLIS)

        vm.checkInactivityTimeout()

        assertEquals("HomeNet", vm.uiState.value.ssid)
    }

    @Test
    fun `an open QR code keeps the form for thirty minutes and not longer`() =
        runTest {
            vm = startApp(virtualClock(), withTimer = true)
            fillForm()
            advanceTimeBy(9 * ONE_MINUTE_MILLIS)
            vm.setShowQrSheet(true)

            advanceTimeBy(OPEN_QR_LIMIT_MILLIS - 1)
            assertTrue(vm.uiState.value.showQrSheet)
            assertEquals("HomeNet", vm.uiState.value.ssid)

            advanceTimeBy(2)
            assertFormIsEmptyAndSaysWhy()
        }

    @Test
    fun `waking the phone with an open QR code keeps the form too`() {
        fillForm()
        vm.setShowQrSheet(true)
        vm.onPause()
        clock.advanceBy(OPEN_QR_LIMIT_MILLIS - 1)
        vm.onResume()
        assertTrue(vm.uiState.value.showQrSheet)

        clock.advanceBy(1)
        vm.onResume()
        assertFormIsEmptyAndSaysWhy()
    }

    @Test
    fun `closing the QR code starts the normal ten minutes`() =
        runTest {
            vm = startApp(virtualClock(), withTimer = true)
            fillForm()
            vm.setShowQrSheet(true)
            advanceTimeBy(2 * PRIVACY_LIMIT_MILLIS)
            vm.setShowQrSheet(false)

            advanceTimeBy(PRIVACY_LIMIT_MILLIS - 1)
            assertEquals("HomeNet", vm.uiState.value.ssid)

            advanceTimeBy(2)
            assertFormIsEmptyAndSaysWhy()
        }

    @Test
    fun `every detail falls under the limit on its own`() {
        val details =
            mapOf<String, CustomerIntakeViewModel.() -> Unit>(
                "name" to { onCustomerNameChanged("Jordan Example") },
                "phone" to { onCustomerPhoneChanged("3125550142") },
                "account number" to { onAccountNumberChanged("A-1042") },
                "network name" to { onSsidChanged("HomeNet") },
                "password" to { onPasswordChanged("sunny-lake-42") },
            )
        details.forEach { (label, type) ->
            vm.clearFormWithUndo()
            vm.type()
            clock.advanceBy(PRIVACY_LIMIT_MILLIS)

            reopenAfterAndroidClosedTheApp()

            assertEquals(label, CustomerIntakeUiState(clearedForPrivacy = true), vm.uiState.value)
        }
    }

    @Test
    fun `Wi-Fi options of a form emptied by hand do not reach the next customer`() {
        vm.onSsidChanged("HomeNet")
        vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.WPA3_SAE)
        vm.onHiddenNetworkChanged(true)
        vm.onPasswordVisibilityToggled()
        vm.onSsidChanged("")
        clock.advanceBy(PRIVACY_LIMIT_MILLIS)

        reopenAfterAndroidClosedTheApp()

        // No customer details were taken away, so there is no note either.
        assertEquals(CustomerIntakeUiState(), vm.uiState.value)
    }

    @Test
    fun `options chosen first do not change back while the form is open`() =
        runTest {
            vm = startApp(virtualClock(), withTimer = true)
            vm.onHiddenNetworkChanged(true)
            advanceTimeBy(2 * PRIVACY_LIMIT_MILLIS)
            assertTrue("app never left", vm.uiState.value.isHiddenNetwork)

            vm.onHiddenNetworkChanged(true)
            vm.onPause()
            vm.onResume()
            advanceTimeBy(2 * PRIVACY_LIMIT_MILLIS)
            assertTrue("back from another app", vm.uiState.value.isHiddenNetwork)
        }

    @Test
    fun `details past the limit are gone before the form is drawn`() {
        fillForm()
        clock.advanceBy(PRIVACY_LIMIT_MILLIS)

        reopenAfterAndroidClosedTheApp()

        assertFormIsEmptyAndSaysWhy()
        assertNoDetailsAreSaved()
    }

    @Test
    fun `a saved time that lies ahead counts as past the limit`() {
        fillForm()
        clock.setTime(500L)

        reopenAfterAndroidClosedTheApp()

        assertFormIsEmptyAndSaysWhy()
    }

    @Test
    fun `New customer leaves nothing of the last one behind`() {
        fillForm()
        vm.clearFormWithUndo()

        assertNoDetailsAreSaved()
        reopenAfterAndroidClosedTheApp()

        assertEquals(CustomerIntakeUiState(), vm.uiState.value)
    }

    /** A text field remembers what was typed, and Ctrl+Z would bring it back. */
    @Test
    fun `New customer and the limit both ask for new text fields`() {
        val atFirst = vm.formNumber.value
        fillForm()
        vm.clearFormWithUndo()
        val afterNewCustomer = vm.formNumber.value
        assertNotEquals(atFirst, afterNewCustomer)

        clearFormByTimeLimit()
        assertNotEquals(afterNewCustomer, vm.formNumber.value)
    }

    @Test
    fun `Undo saves the details again`() {
        fillForm()
        val before = vm.uiState.value
        assertTrue(vm.undoClearForm(checkNotNull(vm.clearFormWithUndo())))

        reopenAfterAndroidClosedTheApp()

        assertEquals(before, vm.uiState.value)
    }

    @Test
    fun `a form emptied by hand leaves nothing behind`() {
        vm.onCustomerNameChanged("Jordan Example")
        vm.onCustomerNameChanged("")

        assertNoDetailsAreSaved()
        clock.advanceBy(PRIVACY_LIMIT_MILLIS)
        vm.checkInactivityTimeout()

        // Nothing was taken away, so there is nothing to explain.
        assertEquals(CustomerIntakeUiState(), vm.uiState.value)
    }

    @Test
    fun `the note stays until the next detail is typed`() =
        runTest {
            clearFormByTimeLimit()

            vm.onHiddenNetworkChanged(true)
            vm.onPasswordVisibilityToggled()
            vm.onSmsClicked(FakeNavigator())
            advanceUntilIdle()
            assertTrue(vm.uiState.value.clearedForPrivacy)
            assertNotNull(vm.uiState.value.customerNameError)

            vm.onCustomerNameChanged("C")
            assertFalse(vm.uiState.value.clearedForPrivacy)

            reopenAfterAndroidClosedTheApp()
            assertEquals("C", vm.uiState.value.customerName)
            assertFalse(vm.uiState.value.clearedForPrivacy)
        }

    @Test
    fun `the note is still there when Android closes the app before anything is typed`() {
        clearFormByTimeLimit()

        reopenAfterAndroidClosedTheApp()

        assertFormIsEmptyAndSaysWhy()
    }

    @Test
    fun `the note is still there when the limit passes again after an option was chosen`() {
        clearFormByTimeLimit()
        vm.onHiddenNetworkChanged(true)
        clock.advanceBy(PRIVACY_LIMIT_MILLIS)

        reopenAfterAndroidClosedTheApp()

        assertFormIsEmptyAndSaysWhy()
    }

    @Test
    fun `New customer takes the note away`() {
        clearFormByTimeLimit()

        vm.clearFormWithUndo()
        reopenAfterAndroidClosedTheApp()

        assertFalse(vm.uiState.value.clearedForPrivacy)
    }

    @Test
    fun `an endless paste is cut to a size Android can keep`() {
        val paste = "A".repeat(300_000)

        vm.onCustomerNameChanged(paste)
        vm.onCustomerPhoneChanged(paste)
        vm.onAccountNumberChanged(paste)
        vm.onSsidChanged(paste)
        vm.onPasswordChanged(paste)

        val savedCharacters = savedState.keys().sumOf { savedState.get<Any?>(it).toString().length }
        assertTrue("$savedCharacters characters", savedCharacters < 2_000)
        assertNotNull(vm.uiState.value.ssidError)
        assertNotNull(vm.uiState.value.passwordError)
        assertFalse(vm.uiState.value.qrEnabled)
    }

    private fun startApp(
        timeProvider: TimeProvider = clock,
        withTimer: Boolean = false,
    ) = CustomerIntakeViewModel(
        savedStateHandle = savedState,
        settingsStore = store,
        resourceProvider = FakeResourceProvider(),
        timeProvider = timeProvider,
        enableForegroundInactivityTimer = withTimer,
    )

    /** Runs on the same virtual time as the timer in the ViewModel. */
    private fun TestScope.virtualClock() =
        object : TimeProvider {
            override fun elapsedRealtime(): Long = testScheduler.currentTime
        }

    /** The new process gets a copy of what was saved when the app was left. */
    private fun reopenAfterAndroidClosedTheApp(
        timeProvider: TimeProvider = clock,
        withTimer: Boolean = false,
    ) {
        vm.onPause()
        savedState = SavedStateHandle(savedState.keys().associateWith { key -> savedState.get<Any?>(key) })
        vm = startApp(timeProvider, withTimer)
    }

    private fun fillForm() {
        vm.onCustomerNameChanged("Jordan Example")
        vm.onCustomerPhoneChanged("3125550142")
        vm.onAccountNumberChanged("A-1042")
        vm.onSsidChanged("HomeNet")
        vm.onPasswordChanged("sunny-lake-42")
    }

    private fun clearFormByTimeLimit() {
        fillForm()
        clock.advanceBy(PRIVACY_LIMIT_MILLIS)
        vm.checkInactivityTimeout()
        assertFormIsEmptyAndSaysWhy()
    }

    private fun assertFormIsEmptyAndSaysWhy() =
        assertEquals(CustomerIntakeUiState(clearedForPrivacy = true), vm.uiState.value)

    private fun assertNoDetailsAreSaved() {
        val details = setOf("Jordan Example", "3125550142", "A-1042", "HomeNet", "sunny-lake-42")
        assertEquals(emptyList<String>(), savedState.keys().filter { savedState.get<Any?>(it) in details })
        // An empty handle would let AndroidX save the copy from the last rotation again.
        assertTrue(savedState.keys().isNotEmpty())
    }
}
