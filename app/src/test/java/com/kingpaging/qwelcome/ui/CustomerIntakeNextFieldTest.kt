package com.kingpaging.qwelcome.ui

import com.kingpaging.qwelcome.ui.IntakeField.ACCOUNT_NUMBER
import com.kingpaging.qwelcome.ui.IntakeField.CUSTOMER_NAME
import com.kingpaging.qwelcome.ui.IntakeField.CUSTOMER_PHONE
import com.kingpaging.qwelcome.ui.IntakeField.PASSWORD
import com.kingpaging.qwelcome.ui.IntakeField.SSID
import com.kingpaging.qwelcome.util.WifiQrGenerator.SecurityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where the cursor goes after a paste, and when it has to stay. */
class CustomerIntakeNextFieldTest {
    private val filled =
        CustomerIntakeUiState(
            customerName = "Jordan Example",
            customerPhone = "(502) 555-0123",
            accountNumber = "100200300",
            ssid = "Example-Home-5G",
            password = "fiber-demo-2026",
        )

    @Test
    fun `five details from top to bottom`() {
        var form = CustomerIntakeUiState(customerName = filled.customerName)
        assertEquals(CUSTOMER_PHONE, form.fieldToFillAfter(CUSTOMER_NAME))
        form = form.copy(customerPhone = filled.customerPhone)
        assertEquals(ACCOUNT_NUMBER, form.fieldToFillAfter(CUSTOMER_PHONE))
        form = form.copy(accountNumber = filled.accountNumber)
        assertEquals(SSID, form.fieldToFillAfter(ACCOUNT_NUMBER))
        form = form.copy(ssid = filled.ssid)
        assertEquals(PASSWORD, form.fieldToFillAfter(SSID))
        form = form.copy(password = filled.password)
        assertNull(form.fieldToFillAfter(PASSWORD))
    }

    @Test
    fun `starting in the middle goes on at the top`() {
        assertEquals(CUSTOMER_NAME, filled.copy(customerName = "", customerPhone = "").fieldToFillAfter(PASSWORD))
        assertEquals(CUSTOMER_PHONE, filled.copy(customerPhone = "").fieldToFillAfter(CUSTOMER_NAME))
    }

    @Test
    fun `filled fields are skipped`() {
        assertEquals(PASSWORD, filled.copy(password = "").fieldToFillAfter(CUSTOMER_NAME))
    }

    @Test
    fun `an open network needs no password`() {
        val open = filled.copy(password = "", securityType = SecurityType.OPEN)
        assertNull(open.fieldToFillAfter(SSID))
        assertEquals(CUSTOMER_NAME, open.copy(customerName = "").fieldToFillAfter(SSID))
    }

    @Test
    fun `a value with an error keeps the cursor`() {
        val form = CustomerIntakeUiState()
        assertNull(form.copy(customerName = "Jordan Example", customerNameError = "x").fieldToFillAfter(CUSTOMER_NAME))
        // Too short is no error yet while the cursor is still in the field.
        assertNull(form.copy(customerPhone = "555").fieldToFillAfter(CUSTOMER_PHONE))
        assertNull(form.copy(password = "fiber-1").fieldToFillAfter(PASSWORD))
        assertNull(form.copy(accountNumber = "100200", accountNumberError = "x").fieldToFillAfter(ACCOUNT_NUMBER))
        assertNull(form.copy(ssid = "a\nb", ssidError = "x").fieldToFillAfter(SSID))
    }

    @Test
    fun `a value with a hint keeps the cursor`() {
        val form = CustomerIntakeUiState()
        assertNull(form.copy(ssid = "Example-Home ").fieldToFillAfter(SSID))
        assertNull(form.copy(ssid = "Example\u200BHome").fieldToFillAfter(SSID))
        assertNull(form.copy(password = " fiber-demo-2026").fieldToFillAfter(PASSWORD))
        assertNull(form.copy(password = "fiber\u200Bdemo-2026").fieldToFillAfter(PASSWORD))
    }

    @Test
    fun `one word counts, unless it looks like a suggested or swiped one`() {
        val form = CustomerIntakeUiState()
        assertEquals(CUSTOMER_PHONE, form.copy(customerName = "Example").fieldToFillAfter(CUSTOMER_NAME))
        assertEquals(CUSTOMER_PHONE, form.copy(customerName = "Jordan Example ").fieldToFillAfter(CUSTOMER_NAME))
        assertNull(form.copy(customerName = "Example ").fieldToFillAfter(CUSTOMER_NAME))
        assertEquals(PASSWORD, form.copy(ssid = "Example").fieldToFillAfter(SSID))
        assertNull(form.copy(password = "mountains").fieldToFillAfter(PASSWORD))
        assertEquals(CUSTOMER_NAME, form.copy(password = "mountains7").fieldToFillAfter(PASSWORD))
    }

    @Test
    fun `nothing and a short account number keep the cursor`() {
        val form = CustomerIntakeUiState(accountNumber = "100")
        assertNull(form.fieldToFillAfter(ACCOUNT_NUMBER))
        assertNull(form.copy(customerName = "   ").fieldToFillAfter(CUSTOMER_NAME))
        IntakeField.entries.forEach { assertNull(CustomerIntakeUiState().fieldToFillAfter(it)) }
    }
}
