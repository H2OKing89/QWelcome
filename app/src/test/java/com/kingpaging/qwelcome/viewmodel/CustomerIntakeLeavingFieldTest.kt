package com.kingpaging.qwelcome.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.ui.IntakeField
import com.kingpaging.qwelcome.util.PhoneUtils
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** What the form says about a phone number and a password while they are typed, and once they are left. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerIntakeLeavingFieldTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mockStore = mockk<SettingsStore>(relaxed = true)
    private val fakeResourceProvider = FakeResourceProvider()
    private val fakeTimeProvider = FakeTimeProvider(10_000L)
    private val savedStateHandle = SavedStateHandle()
    private val vm = newViewModel()

    @Test
    fun `a number being typed is only an error after the field is left`() {
        "5025550123".indices.forEach { end ->
            vm.onCustomerPhoneChanged("5025550123".take(end + 1))
            assertNull(vm.uiState.value.customerPhoneError)
            assertEquals((end + 1).takeIf { it < 10 }, vm.uiState.value.unfinishedPhoneDigits)
        }
        "+1 (502) 555-01".indices.forEach { end ->
            vm.onCustomerPhoneChanged("+1 (502) 555-01".take(end + 1))
            assertNull(vm.uiState.value.customerPhoneError)
        }

        vm.onFieldLeft(IntakeField.CUSTOMER_PHONE)

        assertEquals(
            fakeResourceProvider.getString(R.string.error_phone_partial, 8),
            vm.uiState.value.customerPhoneError,
        )
        assertEquals("+1 (502) 555-01", vm.uiState.value.customerPhone)
        assertNull(vm.uiState.value.unfinishedPhoneDigits)

        // Going on where it was left is calm again.
        vm.onCustomerPhoneChanged("+1 (502) 555-012")
        assertNull(vm.uiState.value.customerPhoneError)
    }

    @Test
    fun `what more typing cannot cure is an error at once`() {
        listOf("+47", "50255501234", "0025550123", "5021550123").forEach { phone ->
            vm.onCustomerPhoneChanged(phone)
            assertNotNull(phone, vm.uiState.value.customerPhoneError)
        }
        listOf("a".repeat(64), "fiber\ndemo", "a\nb").forEach { password ->
            vm.onPasswordChanged(password)
            assertNotNull(password, vm.uiState.value.passwordError)
        }
    }

    @Test
    fun `a complete number is grouped when the field is left`() {
        listOf("5025550123", "1 502 555 0123", "+15025550123", "502.555.0123", "(502) 555-0123").forEach { phone ->
            vm.onCustomerPhoneChanged(phone)
            vm.onFieldLeft(IntakeField.CUSTOMER_PHONE)
            assertEquals("(502) 555-0123", vm.uiState.value.customerPhone)
            assertNull(vm.uiState.value.customerPhoneError)
        }
    }

    @Test
    fun `leaving empty and other fields shows nothing`() {
        IntakeField.entries.forEach(vm::onFieldLeft)
        assertEquals(CustomerIntakeUiState(), vm.uiState.value)
    }

    @Test
    fun `leaving a field is no activity and keeps the grouped number after Android closed the app`() {
        vm.onCustomerPhoneChanged("5025550123")
        fakeTimeProvider.setTime(10_000L + 9 * 60_000L)
        vm.onFieldLeft(IntakeField.CUSTOMER_PHONE)
        val reopened =
            newViewModel()
        assertEquals("(502) 555-0123", reopened.uiState.value.customerPhone)

        fakeTimeProvider.setTime(10_000L + 10 * 60_000L)
        vm.onResume()
        assertEquals("", vm.uiState.value.customerPhone)
    }

    @Test
    fun `a short password is only an error after the field is left`() {
        vm.onPasswordChanged("short")
        assertNull(vm.uiState.value.passwordError)
        assertFalse(vm.uiState.value.qrEnabled)

        vm.onFieldLeft(IntakeField.PASSWORD)
        assertNotNull(vm.uiState.value.passwordError)

        vm.onPasswordChanged("shorter")
        assertNull(vm.uiState.value.passwordError)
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
            vm.onFieldLeft(IntakeField.CUSTOMER_PHONE)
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
            "150255501234" to fakeResourceProvider.getString(R.string.error_phone_too_many_digits, 11),
            "1502555" to fakeResourceProvider.getString(R.string.error_phone_partial, 6),
            "1025550123" to fakeResourceProvider.getString(R.string.error_phone_partial, 9),
            "10025550123" to fakeResourceProvider.getString(R.string.error_phone_area_code, '0'),
            "5021550123" to fakeResourceProvider.getString(R.string.error_phone_exchange, '1'),
            "+47 22" to fakeResourceProvider.getString(R.string.error_phone_foreign),
        ).forEach { (phone, hint) ->
            vm.onCustomerPhoneChanged(phone)
            vm.onFieldLeft(IntakeField.CUSTOMER_PHONE)
            assertEquals(phone, hint, vm.uiState.value.customerPhoneError)
        }
    }

    @Test
    fun `leaving a field while the message is prepared keeps its errors, an edit does not`() =
        runTest {
            listOf(true, false).forEach { onlyLeft ->
                val template = CompletableDeferred<Template>()
                every { mockStore.activeTemplateFlow } returns flow { emit(template.await()) }
                vm.onCustomerNameChanged("")
                vm.onCustomerPhoneChanged("5025550123")

                vm.onSmsClicked(FakeNavigator())
                runCurrent()
                if (onlyLeft) vm.onFieldLeft(IntakeField.CUSTOMER_PHONE) else vm.onCustomerPhoneChanged("5025550124")
                template.complete(Template(id = "test", name = "Test", content = "Hi {{ customer_name }}, {{ ssid }}"))
                advanceUntilIdle()

                assertEquals(onlyLeft, vm.uiState.value.customerNameError != null)
                assertEquals(if (onlyLeft) "(502) 555-0123" else "5025550124", vm.uiState.value.customerPhone)
            }
        }

    @Test
    fun `a message still being prepared does not take away what the QR code needs`() =
        runTest {
            val template = CompletableDeferred<Template>()
            every { mockStore.activeTemplateFlow } returns flow { emit(template.await()) }
            vm.onCustomerNameChanged("Jordan Example")
            vm.onSsidChanged("Example-Home-5G")

            vm.onShareClicked(FakeNavigator())
            runCurrent()
            vm.onShowQrClicked()
            template.complete(Template(id = "test", name = "Test", content = "Hi {{ customer_name }}, {{ ssid }}"))
            advanceUntilIdle()

            assertNotNull(vm.uiState.value.passwordError)
            assertTrue(vm.uiState.value.passwordNeededForQr)
        }

    @Test
    fun `errors of the empty form do not reach the one that Undo brings back`() =
        runTest {
            val template = CompletableDeferred<Template>()
            every { mockStore.activeTemplateFlow } returns flow { emit(template.await()) }
            vm.onCustomerNameChanged("Jordan Example")
            val undo = checkNotNull(vm.clearFormWithUndo())

            vm.onSmsClicked(FakeNavigator())
            runCurrent()
            assertTrue(vm.undoClearForm(undo))
            template.complete(Template(id = "test", name = "Test", content = "Hi {{ customer_name }}, {{ ssid }}"))
            advanceUntilIdle()

            assertEquals("Jordan Example", vm.uiState.value.customerName)
            assertNull(vm.uiState.value.customerNameError)
        }

    private fun newViewModel() =
        CustomerIntakeViewModel(savedStateHandle, mockStore, fakeResourceProvider, fakeTimeProvider, false)
}
