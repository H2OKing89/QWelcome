package com.kingpaging.qwelcome.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val BETWEEN_QUICK_TAPS_MILLIS = 300L

/** Guards against mixing up two customers: repeat taps, taps on another button, and Undo. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerIntakeTapSafetyTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mockStore = mockk<SettingsStore>(relaxed = true)
    private val fakeTimeProvider = FakeTimeProvider(10_000L)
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
                savedStateHandle = SavedStateHandle(),
                settingsStore = mockStore,
                resourceProvider = FakeResourceProvider(),
                timeProvider = fakeTimeProvider,
                enableForegroundInactivityTimer = false,
            )
    }

    @Test
    fun `a repeat tap on the same button is ignored without a message`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.uiEvent.test {
                vm.onSmsClicked(navigator)
                advanceUntilIdle()
                fakeTimeProvider.advanceBy(BETWEEN_QUICK_TAPS_MILLIS)
                vm.onSmsClicked(navigator)
                advanceUntilIdle()

                assertEquals(1, navigator.smsCalls.size)
                expectNoEvents()
            }

            fakeTimeProvider.advanceBy(2_000L)
            vm.onSmsClicked(navigator)
            advanceUntilIdle()
            assertEquals(2, navigator.smsCalls.size)
        }

    @Test
    fun `after no messaging app opened the next tap tries again`() =
        runTest {
            val navigator = FakeNavigator().apply { hasMessagingApp = false }
            fillValidFields()

            repeat(2) {
                vm.onSmsClicked(navigator)
                advanceUntilIdle()
                fakeTimeProvider.advanceBy(BETWEEN_QUICK_TAPS_MILLIS)
            }

            assertEquals(2, navigator.smsCalls.size)
        }

    @Test
    fun `coming back to the app makes the next tap a new request`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.onShareClicked(navigator)
            advanceUntilIdle()
            vm.onPause()
            vm.onResume()
            vm.onShareClicked(navigator)
            advanceUntilIdle()

            assertEquals(2, navigator.shareCalls.size)
        }

    @Test
    fun `every tap on Copy copies`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            repeat(2) { vm.onCopyClicked(navigator) }
            advanceUntilIdle()

            assertEquals(2, navigator.copyCalls.size)
        }

    @Test
    fun `New customer takes the copied message off the clipboard, also from an empty form`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()
            vm.onCopyClicked(navigator)
            advanceUntilIdle()
            val label = navigator.copyCalls.single().label

            assertNotNull(vm.onNewCustomerClicked(navigator))
            assertEquals(listOf(label), navigator.clearedLabels)

            // The privacy limit may have emptied the form before, and it cannot reach the clipboard.
            assertNull(vm.onNewCustomerClicked(navigator))
            assertEquals(listOf(label, label), navigator.clearedLabels)
        }

    @Test
    fun `a copy that is still waiting for storage cannot follow New customer`() =
        runTest {
            val navigator = FakeNavigator()
            val storedTemplate = CompletableDeferred<Template>()
            every { mockStore.activeTemplateFlow } returns flow { emit(storedTemplate.await()) }
            fillValidFields()

            vm.uiEvent.test {
                repeat(2) { vm.onCopyClicked(navigator) }
                runCurrent()
                vm.onNewCustomerClicked(navigator)
                storedTemplate.complete(testTemplate)
                advanceUntilIdle()

                assertEquals(emptyList<FakeNavigator.CopyCall>(), navigator.copyCalls)
                expectNoEvents()
            }

            fillValidFields()
            vm.onCopyClicked(navigator)
            advanceUntilIdle()
            assertEquals(1, navigator.copyCalls.size)
        }

    @Test
    fun `SMS works right after Copy`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.onCopyClicked(navigator)
            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            assertEquals(1, navigator.copyCalls.size)
            assertEquals(1, navigator.smsCalls.size)
        }

    @Test
    fun `fixing a missing field lets the same button work at once`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()
            vm.onCustomerPhoneChanged("")
            vm.onSmsClicked(navigator)
            advanceUntilIdle()
            assertTrue(navigator.smsCalls.isEmpty())

            vm.onCustomerPhoneChanged("2125551234")
            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            assertEquals(1, navigator.smsCalls.size)
        }

    @Test
    fun `a corrected number is used even when SMS is tapped again at once`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.onSmsClicked(navigator)
            advanceUntilIdle()
            vm.onCustomerPhoneChanged("3125559876")
            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            assertEquals(listOf("+12125551234", "+13125559876"), navigator.smsCalls.map { it.phoneNumber })
        }

    @Test
    fun `a tap that is still waiting for storage cannot swallow the next one after a correction`() =
        runTest {
            val navigator = FakeNavigator()
            val storedTemplate = CompletableDeferred<Template>()
            every { mockStore.activeTemplateFlow } returns flow { emit(storedTemplate.await()) }
            fillValidFields()

            vm.onSmsClicked(navigator)
            runCurrent()
            vm.onCustomerPhoneChanged("3125559876")
            storedTemplate.complete(testTemplate)
            advanceUntilIdle()
            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            assertEquals("+13125559876", navigator.smsCalls.last().phoneNumber)
        }

    @Test
    fun `a newly chosen template is used even when SMS is tapped again at once`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()

            vm.onSmsClicked(navigator)
            advanceUntilIdle()
            every { mockStore.activeTemplateFlow } returns
                flowOf(testTemplate.copy(content = "Repair done, {{ customer_name }} {{ ssid }}"))
            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            val lastMessage = navigator.smsCalls.last().message
            assertTrue(lastMessage.startsWith("Repair done"))
        }

    @Test
    fun `SMS can be tried again at once after a storage error`() =
        runTest {
            val navigator = FakeNavigator()
            fillValidFields()
            every { mockStore.activeTemplateFlow } returns
                flowOf(testTemplate.copy(content = testTemplate.content + " {{ tech_signature }}"))
            every { mockStore.techProfileFlow } returnsMany
                listOf(flow { throw IOException("unavailable") }, flowOf(TechProfile("Tech")))

            vm.onSmsClicked(navigator)
            advanceUntilIdle()
            assertTrue(navigator.smsCalls.isEmpty())
            fakeTimeProvider.advanceBy(BETWEEN_QUICK_TAPS_MILLIS)
            vm.onSmsClicked(navigator)
            advanceUntilIdle()

            assertEquals(1, navigator.smsCalls.size)
        }

    @Test
    fun `a failed copy can be tried again at once`() =
        runTest {
            val navigator = FakeNavigator().apply { clipboardSucceeds = false }
            fillValidFields()

            vm.onCopyClicked(navigator)
            advanceUntilIdle()
            navigator.clipboardSucceeds = true
            vm.uiEvent.test {
                vm.onCopyClicked(navigator)
                advanceUntilIdle()
                assertEquals(UiEvent.CopySuccess, awaitItem())
            }
        }

    @Test
    fun `undo can never replace the next customer`() {
        fillValidFields()
        val token = checkNotNull(vm.clearFormWithUndo())

        vm.onCustomerNameChanged("Bob")

        assertFalse(vm.undoClearForm(token))
        assertEquals("Bob", vm.uiState.value.customerName)
    }

    @Test
    fun `leaving the app drops the details behind undo`() {
        fillValidFields()
        val token = checkNotNull(vm.clearFormWithUndo())

        vm.onPause()

        assertFalse(vm.undoClearForm(token))
        assertEquals("", vm.uiState.value.customerName)
    }

    @Test
    fun `the next customer starts with a readable password and undo brings back a hidden one`() {
        fillValidFields()
        vm.onPasswordVisibilityToggled()
        assertFalse(vm.uiState.value.isPasswordVisible)

        val token = checkNotNull(vm.clearFormWithUndo())
        assertTrue(vm.uiState.value.isPasswordVisible)

        vm.undoClearForm(token)
        assertFalse(vm.uiState.value.isPasswordVisible)
    }

    @Test
    fun `undo does not show a password that was hidden since`() {
        fillValidFields()
        val token = checkNotNull(vm.clearFormWithUndo())
        vm.onPasswordVisibilityToggled()

        vm.undoClearForm(token)

        assertEquals("password123", vm.uiState.value.password)
        assertFalse(vm.uiState.value.isPasswordVisible)
    }

    @Test
    fun `a second tap on New customer keeps the first undo`() {
        fillValidFields()
        val token = checkNotNull(vm.clearFormWithUndo())

        assertNull(vm.clearFormWithUndo())

        assertTrue(vm.undoClearForm(token))
        assertEquals("Alice", vm.uiState.value.customerName)
    }

    @Test
    fun `New customer on an empty form still clears its error messages`() =
        runTest {
            vm.onSmsClicked(FakeNavigator())
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.customerNameError)

            assertNull(vm.clearFormWithUndo())

            assertNull(vm.uiState.value.customerNameError)
        }

    @Test
    fun `undo still works after taps on the empty form`() =
        runTest {
            fillValidFields()
            val token = checkNotNull(vm.clearFormWithUndo())

            vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.WPA3_SAE)
            vm.onHiddenNetworkChanged(true)
            vm.onPasswordVisibilityToggled()
            vm.onSmsClicked(FakeNavigator())
            advanceUntilIdle()

            assertTrue(vm.undoClearForm(token))
            assertEquals("Alice", vm.uiState.value.customerName)
        }

    @Test
    fun `clearFormWithUndo restores the manually cleared form`() {
        fillValidFields()
        vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.WPA3_SAE)
        vm.onHiddenNetworkChanged(true)

        val token = checkNotNull(vm.clearFormWithUndo())
        assertEquals("", vm.uiState.value.customerName)

        vm.undoClearForm(token)

        assertEquals("Alice", vm.uiState.value.customerName)
        assertEquals("TestWiFi", vm.uiState.value.ssid)
        assertEquals(WifiQrGenerator.SecurityType.WPA3_SAE, vm.uiState.value.securityType)
        assertTrue(vm.uiState.value.isHiddenNetwork)
    }

    @Test
    fun `discardClearFormUndo prevents restoring an expired clear`() {
        fillValidFields()

        val token = checkNotNull(vm.clearFormWithUndo())
        vm.discardClearFormUndo(token)
        vm.undoClearForm(token)

        assertEquals("", vm.uiState.value.customerName)
    }

    @Test
    fun `discardClearFormUndo does not discard a newer snapshot`() {
        fillValidFields()
        val firstToken = checkNotNull(vm.clearFormWithUndo())
        vm.onCustomerNameChanged("Bob")
        vm.onSsidChanged("SecondWiFi")
        val secondToken = checkNotNull(vm.clearFormWithUndo())

        vm.discardClearFormUndo(firstToken)
        vm.undoClearForm(secondToken)

        assertEquals("Bob", vm.uiState.value.customerName)
        assertEquals("SecondWiFi", vm.uiState.value.ssid)
        assertTrue(firstToken != secondToken)
    }

    @Test
    fun `undoClearForm ignores a stale token and does not clobber the current snapshot`() {
        fillValidFields()
        val firstToken = checkNotNull(vm.clearFormWithUndo())

        vm.onCustomerNameChanged("Bob")
        vm.onSsidChanged("SecondWiFi")
        val secondToken = checkNotNull(vm.clearFormWithUndo())

        // A stale undo (e.g. from a first snackbar still visible when a second clear happened)
        // must not restore or consume the current snapshot.
        vm.undoClearForm(firstToken)
        assertEquals("", vm.uiState.value.customerName)

        // The current token can still restore its own snapshot.
        vm.undoClearForm(secondToken)
        assertEquals("Bob", vm.uiState.value.customerName)
        assertEquals("SecondWiFi", vm.uiState.value.ssid)
    }

    private fun fillValidFields() {
        vm.onCustomerNameChanged("Alice")
        vm.onCustomerPhoneChanged("2125551234")
        vm.onSsidChanged("TestWiFi")
        vm.onPasswordChanged("password123")
        vm.onAccountNumberChanged("ACC-001")
    }
}
