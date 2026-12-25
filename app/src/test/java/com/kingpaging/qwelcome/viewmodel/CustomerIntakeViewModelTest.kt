package com.kingpaging.qwelcome.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.util.PhoneUtils
import com.kingpaging.qwelcome.util.WifiQrGenerator
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CustomerIntakeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mockStore = mockk<SettingsStore>(relaxed = true)
    private val fakeResourceProvider = FakeResourceProvider()
    private val fakeTimeProvider = FakeTimeProvider(10000L) // Start at 10 seconds
    private val savedStateHandle = SavedStateHandle()
    private lateinit var vm: CustomerIntakeViewModel

    private val testTemplate =
        Template(
            id = "550e8400-e29b-41d4-a716-446655440000",
            name = "Test",
            content = "Hello {{ customer_name }}, SSID: {{ ssid }}, PW: {{ password }}, Acct: {{ account_number }}",
        )

    @Before
    fun setup() {
        every { mockStore.techProfileFlow } returns flowOf(TechProfile("Tech", "Sr Tech", "IT"))
        every { mockStore.activeTemplateFlow } returns flowOf(testTemplate)
        vm =
            CustomerIntakeViewModel(
                savedStateHandle = savedStateHandle,
                settingsStore = mockStore,
                resourceProvider = fakeResourceProvider,
                timeProvider = fakeTimeProvider,
                enableForegroundInactivityTimer = false,
            )
    }

    @After
    fun tearDown() {
        vm.onPause()
    }

    @Test
    fun `onCustomerNameChanged updates state and clears error`() {
        vm.onCustomerNameChanged("Alice")
        assertEquals("Alice", vm.uiState.value.customerName)
        assertNull(vm.uiState.value.customerNameError)
    }

    @Test
    fun `onCustomerPhoneChanged updates state with progressive validation`() {
        vm.onCustomerPhoneChanged("555")
        assertEquals("555", vm.uiState.value.customerPhone)
        // Progressive mode shows partial feedback
        assertNotNull(vm.uiState.value.customerPhoneError)
    }

    @Test
    fun `onCustomerPhoneChanged clears error for valid 10-digit number`() {
        vm.onCustomerPhoneChanged("2125551234")
        assertEquals("2125551234", vm.uiState.value.customerPhone)
        assertNull(vm.uiState.value.customerPhoneError)
    }

    @Test
    fun `onSsidChanged updates state`() {
        vm.onSsidChanged("MyNetwork")
        assertEquals("MyNetwork", vm.uiState.value.ssid)
        assertNull(vm.uiState.value.ssidError)
    }

    @Test
    fun `onSsidChanged shows error for SSID exceeding 32 bytes`() {
        // 33 ASCII chars = 33 bytes > 32
        val longSsid = "A".repeat(33)
        vm.onSsidChanged(longSsid)
        assertNotNull(vm.uiState.value.ssidError)
    }

    @Test
    fun `onPasswordChanged updates state`() {
        vm.onPasswordChanged("securepass")
        assertEquals("securepass", vm.uiState.value.password)
        assertNull(vm.uiState.value.passwordError)
    }

    @Test
    fun `onPasswordChanged shows error for short password`() {
        vm.onPasswordChanged("short")
        assertNotNull(vm.uiState.value.passwordError)
    }

    @Test
    fun `onAccountNumberChanged updates state`() {
        vm.onAccountNumberChanged("ACC-123")
        assertEquals("ACC-123", vm.uiState.value.accountNumber)
        assertNull(vm.uiState.value.accountNumberError)
    }

    @Test
    fun `new customer and cleared forms default to mixed personal security`() {
        assertEquals(WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL, vm.uiState.value.securityType)
        fillValidFields()
        vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.WPA3_SAE)
        vm.onHiddenNetworkChanged(true)

        vm.clearFormWithUndo()

        assertEquals(WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL, vm.uiState.value.securityType)
        assertFalse(vm.uiState.value.isOpenNetwork)
        assertFalse(vm.uiState.value.isHiddenNetwork)
        assertEquals("", vm.uiState.value.password)
    }

    @Test
    fun `protected security changes preserve credentials and legacy open toggle clears them`() {
        vm.onSsidChanged("TestWiFi")
        vm.onPasswordChanged("password123")
        WifiQrGenerator.SecurityType.entries.filterNot { it == WifiQrGenerator.SecurityType.OPEN }.forEach { mode ->
            vm.onSecurityTypeChanged(mode)
            assertEquals(mode, vm.uiState.value.securityType)
            assertEquals("password123", vm.uiState.value.password)
            assertTrue(vm.uiState.value.qrEnabled)
        }

        vm.onOpenNetworkChanged(true)
        assertEquals(WifiQrGenerator.SecurityType.OPEN, vm.uiState.value.securityType)
        assertEquals("", vm.uiState.value.password)
        assertNull(vm.uiState.value.passwordError)
        assertTrue(vm.uiState.value.qrEnabled)

        vm.onOpenNetworkChanged(false)
        assertEquals(WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL, vm.uiState.value.securityType)
        assertEquals("", vm.uiState.value.password)
        assertNull(vm.uiState.value.passwordError)
        assertFalse(vm.uiState.value.qrEnabled)
    }

    @Test
    fun `selecting open security skips password validation for template actions`() =
        runTest {
            fillValidFields()
            vm.onPasswordChanged("short")
            assertNotNull(vm.uiState.value.passwordError)

            vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.OPEN)
            val navigator = FakeNavigator()
            vm.onShareClicked(navigator)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.isOpenNetwork)
            assertTrue(vm.uiState.value.qrEnabled)
            assertNull(vm.uiState.value.passwordError)
            assertEquals("", vm.uiState.value.password)
            assertEquals(1, navigator.shareCalls.size)
        }

    @Test
    fun `security and hidden network options update state`() {
        vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.WPA3_SAE)
        vm.onHiddenNetworkChanged(true)

        assertEquals(WifiQrGenerator.SecurityType.WPA3_SAE, vm.uiState.value.securityType)
        assertTrue(vm.uiState.value.isHiddenNetwork)
    }

    @Test
    fun `onSmsClicked with empty fields sets validation errors`() =
        runTest {
            val navigator = FakeNavigator()
            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            assertNotNull(vm.uiState.value.customerNameError)
            assertNotNull(vm.uiState.value.customerPhoneError)
            assertNotNull(vm.uiState.value.ssidError)
            assertNotNull(vm.uiState.value.passwordError)
            assertNotNull(vm.uiState.value.accountNumberError)
            assertTrue(navigator.smsCalls.isEmpty())
        }

    @Test
    fun `one bad field alone stops the message`() =
        runTest {
            val errorOf =
                listOf<Pair<() -> Unit, (CustomerIntakeUiState) -> String?>>(
                    { vm.onCustomerNameChanged(" ") } to { it.customerNameError },
                    { vm.onCustomerPhoneChanged("+47 22 12 34 56") } to { it.customerPhoneError },
                    { vm.onAccountNumberChanged("") } to { it.accountNumberError },
                    { vm.onSsidChanged("") } to { it.ssidError },
                    { vm.onPasswordChanged("short") } to { it.passwordError },
                )
            errorOf.forEachIndexed { spoiled, (spoil, _) ->
                val navigator = FakeNavigator()
                fillValidFields()
                spoil()
                vm.onSmsClicked(navigator)
                advanceUntilIdle()

                assertEquals("field $spoiled", 0, navigator.smsCalls.size)
                val fieldsWithError = errorOf.indices.filter { errorOf[it].second(vm.uiState.value) != null }
                assertEquals(listOf(spoiled), fieldsWithError)
            }
        }

    @Test
    fun `the form accepts exactly the numbers that SMS can use`() {
        listOf(
            "5025550123",
            "(502) 555-0123",
            "+1 (502) 555-0123",
            "15025550123",
            "50255501234",
            "502-555-0123 x5",
            "555",
            "0025550123",
            "5021550123",
            "+47 22 12 34 56",
            "+4722123456",
            "25025550123",
        ).forEach { phone ->
            vm.onCustomerPhoneChanged(phone)
            assertEquals(phone, PhoneUtils.isValid(phone), vm.uiState.value.customerPhoneError == null)
            val onSubmit = CustomerIntakeViewModel.validatePhoneNumber(phone, false, fakeResourceProvider)
            assertEquals(phone, PhoneUtils.isValid(phone), onSubmit == null)
        }
    }

    @Test
    fun `the hint names what is wrong with a number`() {
        mapOf(
            "50255501234" to fakeResourceProvider.getString(R.string.error_phone_too_many_digits, 11),
            "502-555-0123 x5" to fakeResourceProvider.getString(R.string.error_phone_too_many_digits, 11),
            "150255501234" to fakeResourceProvider.getString(R.string.error_phone_too_many_digits, 12),
            "1502555" to fakeResourceProvider.getString(R.string.error_phone_partial, 7),
            "1025550123" to fakeResourceProvider.getString(R.string.error_phone_area_code, '1'),
            "10025550123" to fakeResourceProvider.getString(R.string.error_phone_area_code, '0'),
            "5021550123" to fakeResourceProvider.getString(R.string.error_phone_exchange, '1'),
            "+47 22" to fakeResourceProvider.getString(R.string.error_phone_foreign),
        ).forEach { (phone, hint) ->
            vm.onCustomerPhoneChanged(phone)
            assertEquals(phone, hint, vm.uiState.value.customerPhoneError)
        }
    }

    @Test
    fun `typing in one field keeps the messages on the other fields`() =
        runTest {
            vm.onSmsClicked(FakeNavigator())
            advanceUntilIdle()

            vm.onSsidChanged("TestWiFi")

            assertNull(vm.uiState.value.ssidError)
            assertNotNull(vm.uiState.value.customerPhoneError)
            assertNotNull(vm.uiState.value.passwordError)
        }

    @Test
    fun `onSmsClicked with invalid fields emits ValidationFailed`() =
        runTest {
            val navigator = FakeNavigator()

            vm.uiEvent.test {
                vm.onSmsClicked(navigator)
                advanceUntilIdle()

                val event = awaitItem()
                assertTrue(event is UiEvent.ValidationFailed)
            }
        }

    @Test
    fun `onSmsClicked with valid fields calls navigator openSms`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            assertEquals(1, navigator.smsCalls.size)
            assertEquals("+12125551234", navigator.smsCalls[0].phoneNumber)
            assertTrue(navigator.smsCalls[0].message.contains("Alice"))
        }

    @Test
    fun `onShareClicked with valid fields calls navigator shareText`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.onShareClicked(navigator)
            advanceUntilIdle()

            assertEquals(1, navigator.shareCalls.size)
            assertTrue(navigator.shareCalls[0].message.contains("Alice"))
        }

    @Test
    fun `onCopyClicked with valid fields copies once and confirms only on the button`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.uiEvent.test {
                vm.onCopyClicked(navigator)
                advanceUntilIdle()

                assertEquals(1, navigator.copyCalls.size)
                assertTrue(navigator.copyCalls[0].text.contains("Alice"))

                assertEquals(UiEvent.CopySuccess, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `onCopyClicked when clipboard fails emits ActionFailed and toast`() =
        runTest {
            val navigator = FakeNavigator().apply { clipboardSucceeds = false }
            fillValidFields()

            vm.uiEvent.test {
                vm.onCopyClicked(navigator)
                advanceUntilIdle()

                val event1 = awaitItem()
                assertTrue(event1 is UiEvent.ActionFailed)
                val event2 = awaitItem()
                assertTrue(event2 is UiEvent.ShowToast)
            }
        }

    @Test
    fun `New customer empties every field without a pop-up`() =
        runTest {
            fillValidFields()
            assertTrue(
                vm.uiState.value.customerName
                    .isNotBlank(),
            )

            vm.uiEvent.test {
                vm.clearFormWithUndo()
                advanceUntilIdle()

                // Verify fields are cleared
                assertEquals("", vm.uiState.value.customerName)
                assertEquals("", vm.uiState.value.customerPhone)
                assertEquals("", vm.uiState.value.ssid)
                assertEquals("", vm.uiState.value.password)
                assertEquals("", vm.uiState.value.accountNumber)
                expectNoEvents()
            }
        }

    @Test
    fun `customer data preserves the entered name spelling`() {
        val name = "McDonald O'Neil"

        vm.onCustomerNameChanged(name)

        assertEquals(
            name,
            vm.uiState.value
                .toCustomerData()
                .customerName,
        )
    }

    @Test
    fun `message generation uses template and profile`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.onShareClicked(navigator)
            advanceUntilIdle()

            val message = navigator.shareCalls[0].message
            assertTrue(message.contains("Alice"))
            assertTrue(message.contains("TestWiFi"))
            assertTrue(message.contains("password123"))
            assertTrue(message.contains("ACC-001"))
        }

    @Test
    fun `a message with a broken or a missing detail never leaves the app`() =
        runTest {
            val broken = testTemplate.copy(content = "Hello {{ customer_name }}, {{ ssid }}, {{ pasword }}")
            val incomplete = testTemplate.copy(content = "Hello {{ customer_name }}")
            for (template in listOf(broken, incomplete)) {
                every { mockStore.activeTemplateFlow } returns flowOf(template)
                val navigator = FakeNavigator()
                fillValidFields()
                val blocked = UiEvent.TemplateBlocked(template, TemplateProblems.of(template.content))

                vm.uiEvent.test {
                    vm.onSmsClicked(navigator)
                    assertEquals(blocked, awaitItem())
                    vm.onShareClicked(navigator)
                    assertEquals(blocked, awaitItem())
                    vm.onCopyClicked(navigator)
                    assertEquals(blocked, awaitItem())
                    expectNoEvents()
                }
                assertEquals(0, navigator.smsCalls.size + navigator.shareCalls.size + navigator.copyCalls.size)
            }
        }

    @Test
    fun `onSmsClicked without phone number shows phone error`() =
        runTest {
            val navigator = FakeNavigator()
            vm.onCustomerNameChanged("Alice")
            vm.onSsidChanged("TestWiFi")
            vm.onPasswordChanged("password123")
            vm.onAccountNumberChanged("ACC-001")
            // No phone number set

            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            assertNotNull(vm.uiState.value.customerPhoneError)
            assertTrue(navigator.smsCalls.isEmpty())
        }

    @Test
    fun `onShareClicked without phone number succeeds`() =
        runTest {
            val navigator = FakeNavigator()
            vm.onCustomerNameChanged("Alice")
            vm.onSsidChanged("TestWiFi")
            vm.onPasswordChanged("password123")
            vm.onAccountNumberChanged("ACC-001")
            // No phone — share doesn't require it

            vm.onShareClicked(navigator)
            advanceUntilIdle()

            assertEquals(1, navigator.shareCalls.size)
        }

    @Test
    fun `onShareClicked only requires optional fields used by active template`() =
        runTest {
            every { mockStore.activeTemplateFlow } returns
                flowOf(
                    testTemplate.copy(content = "Hello {{ customer_name }}, {{ ssid }}"),
                )
            val navigator = FakeNavigator()
            vm.onCustomerNameChanged("Alice")
            vm.onSsidChanged("TestWiFi")

            vm.onShareClicked(navigator)
            advanceUntilIdle()

            assertEquals(1, navigator.shareCalls.size)
            assertNull(vm.uiState.value.passwordError)
            assertNull(vm.uiState.value.accountNumberError)
        }

    @Test
    fun `auto-clear clears form after timeout on resume`() =
        runTest {
            fillValidFields()
            assertTrue(
                vm.uiState.value.customerName
                    .isNotBlank(),
            )

            vm.uiEvent.test {
                // Simulate going to background
                vm.onPause()

                // Advance time by more than 10 minutes
                fakeTimeProvider.advanceBy(11 * 60 * 1000L)

                // Resume - should auto-clear and say so on the form, not in a pop-up
                vm.onResume()
                advanceUntilIdle()

                // Verify fields are cleared
                assertEquals("", vm.uiState.value.customerName)
                assertEquals("", vm.uiState.value.customerPhone)
                assertTrue(vm.uiState.value.clearedForPrivacy)
                expectNoEvents()
            }
        }

    @Test
    fun `auto-clear does not clear form if timeout not reached`() =
        runTest {
            fillValidFields()
            val originalName = vm.uiState.value.customerName

            // Simulate going to background
            vm.onPause()

            // Advance time by less than 10 minutes
            fakeTimeProvider.advanceBy(5 * 60 * 1000L)

            // Resume - should NOT clear
            vm.onResume()
            advanceUntilIdle()

            // Verify fields are NOT cleared
            assertEquals(originalName, vm.uiState.value.customerName)
        }

    @Test
    fun `the limit check empties the form after ten minutes`() {
        fillValidFields()

        fakeTimeProvider.advanceBy(10 * 60 * 1000L)
        vm.checkInactivityTimeout()

        assertEquals("", vm.uiState.value.customerName)
        assertEquals("", vm.uiState.value.ssid)
    }

    @Test
    fun `auto-clear clears form from zero-valued activity timestamp`() =
        runTest {
            val zeroTimeProvider = FakeTimeProvider()
            val zeroTimestampState = SavedStateHandle()
            val zeroTimestampVm =
                CustomerIntakeViewModel(
                    savedStateHandle = zeroTimestampState,
                    settingsStore = mockStore,
                    resourceProvider = fakeResourceProvider,
                    timeProvider = zeroTimeProvider,
                    enableForegroundInactivityTimer = false,
                )

            zeroTimestampVm.onCustomerNameChanged("Alice")
            zeroTimeProvider.advanceBy(10 * 60 * 1000L)

            zeroTimestampVm.onResume()
            advanceUntilIdle()

            assertEquals("", zeroTimestampVm.uiState.value.customerName)
        }

    @Test
    fun `auto-clear clears form when saved timestamp is later than current elapsed time`() =
        runTest {
            // Simulates a device reboot: elapsedRealtime() resets to a small value while the
            // SavedStateHandle still holds a timestamp recorded before the reboot (larger value).
            val futureTimeProvider = FakeTimeProvider(1_000_000L)
            val rebootState = SavedStateHandle()
            val rebootVm =
                CustomerIntakeViewModel(
                    savedStateHandle = rebootState,
                    settingsStore = mockStore,
                    resourceProvider = fakeResourceProvider,
                    timeProvider = futureTimeProvider,
                    enableForegroundInactivityTimer = false,
                )

            rebootVm.onCustomerNameChanged("Alice")

            // elapsedRealtime() now reports a value lower than the saved timestamp.
            futureTimeProvider.setTime(500L)

            rebootVm.onResume()
            advanceUntilIdle()

            assertEquals("", rebootVm.uiState.value.customerName)
        }

    @Test
    fun `passwordless template actions preserve invalid credentials and keep QR disabled`() =
        runTest {
            every { mockStore.activeTemplateFlow } returns
                flowOf(testTemplate.copy(content = "Hello {{customer_name}}, {{ssid}}"))
            fillValidFields()
            vm.onPasswordChanged("a".repeat(64))
            val navigator = FakeNavigator()

            vm.onCopyClicked(navigator)
            advanceUntilIdle()

            assertEquals(1, navigator.copyCalls.size)
            assertNotNull(vm.uiState.value.passwordError)
            assertFalse(vm.uiState.value.qrEnabled)
            vm.setShowQrSheet(true)
            assertFalse(vm.uiState.value.showQrSheet)
        }

    @Test
    fun `signature placeholders tolerate whitespace in customer actions`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()
            listOf("{{tech_signature}}", "{{ tech_signature }}", "{{  tech_signature  }}").forEach { signature ->
                every { mockStore.activeTemplateFlow } returns
                    flowOf(testTemplate.copy(content = "Hello {{customer_name}}, {{ssid}} $signature"))
                vm.onShareClicked(navigator)
                advanceUntilIdle()
                val message = navigator.shareCalls.last().message
                assertTrue(message.contains("Tech\nSr Tech\nIT"))
                fakeTimeProvider.advanceBy(2_000L)
            }
        }

    @Test
    fun `SMS recipient and message use the clicked form while profile loading suspends`() =
        runTest {
            val profileReady = CompletableDeferred<TechProfile>()
            every { mockStore.activeTemplateFlow } returns
                flowOf(testTemplate.copy(content = testTemplate.content + " {{tech_signature}}"))
            every { mockStore.techProfileFlow } returns flow { emit(profileReady.await()) }
            fillValidFields()
            val navigator = FakeNavigator()

            vm.onSmsClicked(navigator)
            runCurrent()
            vm.onCustomerNameChanged("Bob")
            vm.onCustomerPhoneChanged("3125559876")
            vm.onSsidChanged("OtherWiFi")
            profileReady.complete(TechProfile("Tech"))
            advanceUntilIdle()

            assertEquals("+12125551234", navigator.smsCalls.single().phoneNumber)
            val message = navigator.smsCalls.single().message
            assertTrue(message.contains("Alice"))
            assertTrue(message.contains("TestWiFi"))
            assertEquals("Bob", vm.uiState.value.customerName)
            assertEquals("3125559876", vm.uiState.value.customerPhone)
        }

    @Test
    fun `actions snapshot the form before their coroutine starts`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()
            vm.onShareClicked(navigator)
            vm.onCustomerNameChanged("Bob")
            advanceUntilIdle()
            val message = navigator.shareCalls.single().message
            assertTrue(message.contains("Alice"))
            assertEquals("Bob", vm.uiState.value.customerName)
        }

    @Test
    fun `storage failures produce feedback instead of escaping the action coroutine`() =
        runTest {
            every { mockStore.activeTemplateFlow } returns flow { throw IOException("unavailable") }
            fillValidFields()
            vm.uiEvent.test {
                vm.onShareClicked(FakeNavigator())
                advanceUntilIdle()
                assertEquals(UiEvent.ActionFailed, awaitItem())
                assertTrue(awaitItem() is UiEvent.ShowToast)
            }
        }

    private fun fillValidFields() {
        vm.onCustomerNameChanged("Alice")
        vm.onCustomerPhoneChanged("2125551234")
        vm.onSsidChanged("TestWiFi")
        vm.onPasswordChanged("password123")
        vm.onAccountNumberChanged("ACC-001")
    }
}
