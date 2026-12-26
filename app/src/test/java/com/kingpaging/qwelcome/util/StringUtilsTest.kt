package com.kingpaging.qwelcome.util

import org.junit.Assert.assertEquals
import org.junit.Test

class StringUtilsTest {
    @Test
    fun `names in capitals come out as people write them`() {
        mapOf(
            "JORDAN EXAMPLE" to "Jordan Example",
            "MARY-JANE EXAMPLE" to "Mary-Jane Example",
            "TJ" to "TJ",
            "JD EXAMPLE" to "JD Example",
            "JORDAN EXAMPLE III" to "Jordan Example III",
            "JORDAN EXAMPLE II" to "Jordan Example II",
            "JORDAN EXAMPLE IV, TRUSTEE" to "Jordan Example IV, Trustee",
            "J.R. EXAMPLE" to "J.R. Example",
            "MARY (MOLLY) EXAMPLE" to "Mary (Molly) Example",
            "JORDAN/SAM EXAMPLE" to "Jordan/Sam Example",
            "DEBRA'S PLACE" to "Debra's Place",
            "DEBRA’S PLACE" to "Debra’s Place",
            "SEAN O'EXAMPLE" to "Sean O'Example",
            "O'SULLIVAN" to "O'Sullivan",
            "JORDAN EXAMPLE JR" to "Jordan Example Jr",
            "JORDAN EXAMPLE SR." to "Jordan Example Sr.",
            "ÉLODIE EXAMPLE" to "Élodie Example",
        ).forEach { (typed, expected) -> assertEquals(expected, StringUtils.toTitleCase(typed)) }
    }

    @Test
    fun `short words that are no initials stay words`() {
        mapOf(
            "MR EXAMPLE" to "Mr Example",
            "MS EXAMPLE" to "Ms Example",
            "DR EXAMPLE" to "Dr Example",
            "ST EXAMPLE" to "St Example",
            "NG" to "Ng",
            "TY EXAMPLE" to "Ty Example",
            "AL EXAMPLE" to "Al Example",
            "JORDAN NG" to "Jordan Ng",
            "" to "",
            "  " to "  ",
        ).forEach { (typed, expected) -> assertEquals(expected, StringUtils.toTitleCase(typed)) }
    }
}
