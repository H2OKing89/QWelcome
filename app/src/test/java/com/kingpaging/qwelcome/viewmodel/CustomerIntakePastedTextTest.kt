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
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NO_BREAK_SPACE = "\u00A0"

/** What stands between two lines or two table cells in text that was copied from another app. */
private val COPIED_BREAKS =
    mapOf(
        "line break" to "\n",
        "Windows line break" to "\r\n",
        "old Mac line break" to "\r",
        "tab between cells" to "\t",
        "empty line" to "\n\n",
        "soft line break from Word" to "\u000B",
        "line separator" to "\u2028",
        "indented next line" to "\r\n    ",
        "no-break space before the break" to "$NO_BREAK_SPACE\r\n",
    )

/** What copied text can hold without anybody seeing it, or what looks like a normal space. */
private val HIDDEN_CHARACTERS =
    mapOf(
        "no-break space" to NO_BREAK_SPACE,
        "narrow no-break space" to "\u202F",
        "zero width space" to "\u200B",
        "byte order mark" to "\uFEFF",
        "end of text direction" to "\u202C",
        "soft hyphen" to "\u00AD",
        "next line control" to "\u0085",
        "invisible tag outside the basic plane" to "\uDB40\uDC01",
    )

/** Details are pasted from the customer's account in another app. What a field shows has to be what goes out. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerIntakePastedTextTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val template =
        Template(
            id = "welcome",
            name = "Welcome",
            content = "{{ customer_name }}|{{ account_number }}|{{ ssid }}|{{ password }}",
        )
    private val store = mockk<SettingsStore> { every { activeTemplateFlow } returns flowOf(template) }
    private val resources = FakeResourceProvider()
    private val vm =
        CustomerIntakeViewModel(
            savedStateHandle = SavedStateHandle(),
            settingsStore = store,
            resourceProvider = resources,
            timeProvider = FakeTimeProvider(1L),
            enableForegroundInactivityTimer = false,
        )
    private val form: CustomerIntakeUiState
        get() = vm.uiState.value
    private val moreThanOneLine = resources.getString(R.string.error_wifi_more_than_one_line)

    @Test
    fun `a break inside a name, phone or account number shows as one space and goes out as one`() =
        runTest {
            COPIED_BREAKS.forEach { (kind, lineBreak) ->
                paste(
                    name = "Jordan${lineBreak}Example",
                    phone = "(502)${lineBreak}555-0123",
                    account = "100${lineBreak}200",
                )

                assertEquals(kind, "Jordan Example", form.customerName)
                assertEquals(kind, "(502) 555-0123", form.customerPhone)
                assertEquals(kind, "100 200", form.accountNumber)
                assertSent(kind, "Jordan Example|100 200|Example-Home-5G|fiber-demo-2026")
            }
        }

    @Test
    fun `a break around a name, phone or account number does not go out`() =
        runTest {
            COPIED_BREAKS.forEach { (kind, lineBreak) ->
                listOf<(String) -> String>({ lineBreak + it }, { it + lineBreak }, { lineBreak + it + lineBreak })
                    .forEach { copied ->
                        paste(
                            name = copied("Jordan Example"),
                            phone = copied("(502) 555-0123"),
                            account = copied("100200"),
                        )

                        assertEquals(kind, "Jordan Example", form.customerName.trim(' '))
                        assertEquals(kind, "(502) 555-0123", form.customerPhone.trim(' '))
                        assertEquals(kind, "100200", form.accountNumber.trim(' '))
                        assertSent(kind, "Jordan Example|100200|Example-Home-5G|fiber-demo-2026")
                    }
            }
        }

    @Test
    fun `first and last name pasted one after the other stay apart`() {
        vm.onCustomerNameChanged("Jordan\r\n")
        vm.onCustomerNameChanged(form.customerName + "Example\r\n")

        assertEquals("Jordan Example", form.toCustomerData().customerName)
    }

    @Test
    fun `spaces from a web page become normal spaces`() {
        paste(
            name = "JORDAN${NO_BREAK_SPACE}EXAMPLE$NO_BREAK_SPACE",
            phone = "(502)${NO_BREAK_SPACE}555-0123",
            account = "100${NO_BREAK_SPACE}200",
        )

        assertEquals("Jordan Example", form.toCustomerData().customerName)
        assertEquals("(502) 555-0123", form.customerPhone)
        assertNull(form.customerPhoneError)
        assertEquals("100 200", form.accountNumber)
    }

    @Test
    fun `typed spaces are left alone`() {
        vm.onCustomerNameChanged(" Jordan  ")
        vm.onSsidChanged("Example ")

        assertEquals(" Jordan  ", form.customerName)
        assertEquals("Example ", form.ssid)
    }

    @Test
    fun `a break around a network name or password is dropped`() =
        runTest {
            // What stands on the same line can belong to the value, so it is not part of this test.
            (COPIED_BREAKS - "no-break space before the break" - "indented next line").forEach { (kind, lineBreak) ->
                listOf<(String) -> String>({ lineBreak + it }, { it + lineBreak }, { lineBreak + it + lineBreak })
                    .forEach { copied ->
                        paste(ssid = copied("Example-Home-5G"), password = copied("fiber-demo-2026"))

                        assertEquals(kind, "Example-Home-5G", form.ssid)
                        assertEquals(kind, "fiber-demo-2026", form.password)
                        assertTrue(kind, form.qrEnabled)
                        assertSent(kind, "Jordan Example|100200|Example-Home-5G|fiber-demo-2026")
                    }
            }
        }

    @Test
    fun `a break inside a network name keeps it from going out in any way`() =
        runTest {
            COPIED_BREAKS.forEach { (kind, lineBreak) ->
                paste(ssid = "Example${lineBreak}Home-5G")

                assertEquals(kind, moreThanOneLine, form.ssidError)
                assertNothingGoesOut(kind)
            }
        }

    @Test
    fun `a break inside a password keeps it from going out in any way`() =
        runTest {
            COPIED_BREAKS.forEach { (kind, lineBreak) ->
                paste(password = "fiber-demo${lineBreak}2026")

                assertEquals(kind, moreThanOneLine, form.passwordError)
                assertNothingGoesOut(kind)
            }
        }

    @Test
    fun `the length of a value is not blamed for a second line`() {
        paste(ssid = "Example-Home-5G\n" + "x".repeat(40), password = "abc\ndef")

        assertEquals(moreThanOneLine, form.ssidError)
        assertEquals(moreThanOneLine, form.passwordError)
    }

    @Test
    fun `spaces beside Wi-Fi details are pointed out and never removed`() {
        listOf(" ", NO_BREAK_SPACE).forEach { space ->
            // The empty next line goes, the space on the line of the value stays.
            paste(ssid = "Example-Home-5G$space\r\n   ", password = "\n${space}fiber-demo-2026")

            assertEquals("Example-Home-5G$space", form.ssid)
            assertEquals("${space}fiber-demo-2026", form.password)
            assertTrue(form.ssidHasOuterSpace)
            assertTrue(form.passwordHasOuterSpace)
        }
    }

    @Test
    fun `characters nobody can see in Wi-Fi details are pointed out and never removed`() {
        HIDDEN_CHARACTERS.forEach { (kind, hidden) ->
            listOf("Example${hidden}Home", "ExampleHome$hidden", "${hidden}ExampleHome").forEach { copied ->
                paste(ssid = copied, password = copied)

                assertEquals(kind, copied, form.ssid)
                assertEquals(kind, copied, form.password)
                assertTrue(kind, form.ssidHasHiddenCharacter)
                assertTrue(kind, form.passwordHasHiddenCharacter)
            }
        }

        vm.onOpenNetworkChanged(true)
        assertFalse(form.passwordHasHiddenCharacter)
    }

    @Test
    fun `characters that can be seen in Wi-Fi details are not pointed out`() {
        listOf("", " My Cafe Guest ", "Caf\u00E9; \"5G\"", "\u5BB6\u5EAD", "Home \uD83C\uDFE0").forEach { value ->
            paste(ssid = value, password = value)

            assertFalse(value, form.ssidHasHiddenCharacter)
            assertFalse(value, form.passwordHasHiddenCharacter)
        }
    }

    private fun paste(
        name: String = "Jordan Example",
        phone: String = "(502) 555-0123",
        account: String = "100200",
        ssid: String = "Example-Home-5G",
        password: String = "fiber-demo-2026",
    ) {
        vm.onCustomerNameChanged(name)
        vm.onCustomerPhoneChanged(phone)
        vm.onAccountNumberChanged(account)
        vm.onSsidChanged(ssid)
        vm.onPasswordChanged(password)
    }

    private fun TestScope.assertSent(
        kind: String,
        message: String,
    ) {
        val navigator = FakeNavigator()
        vm.onSmsClicked(navigator)
        vm.onShareClicked(navigator)
        vm.onCopyClicked(navigator)
        advanceUntilIdle()

        assertEquals(kind, listOf("+15025550123" to message), navigator.smsCalls.map { it.phoneNumber to it.message })
        assertEquals(kind, listOf(message), navigator.shareCalls.map { it.message })
        assertEquals(kind, listOf(message), navigator.copyCalls.map { it.text })
    }

    private fun TestScope.assertNothingGoesOut(kind: String) {
        val navigator = FakeNavigator()
        vm.onSmsClicked(navigator)
        vm.onShareClicked(navigator)
        vm.onCopyClicked(navigator)
        advanceUntilIdle()

        assertEquals(kind, 0, navigator.smsCalls.size + navigator.shareCalls.size + navigator.copyCalls.size)
        assertFalse(kind, form.qrEnabled)
        vm.setShowQrSheet(true)
        assertFalse(kind, form.showQrSheet)
    }
}
