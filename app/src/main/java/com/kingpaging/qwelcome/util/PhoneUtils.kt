package com.kingpaging.qwelcome.util

/**
 * Utility object for phone number validation and normalization.
 *
 * ============================================================================
 * IMPORTANT: US-ONLY PHONE NUMBER SUPPORT
 * ============================================================================
 * This utility is designed EXCLUSIVELY for United States phone numbers
 * following the North American Numbering Plan (NANP).
 *
 * Supported formats:
 * - 10-digit: (XXX) XXX-XXXX, XXX-XXX-XXXX, XXXXXXXXXX
 * - 11-digit: 1-XXX-XXX-XXXX, 1XXXXXXXXXX (with US country code)
 *
 * NOT supported:
 * - International numbers (non-US country codes)
 * - Canadian numbers (even though they share NANP, this app targets US only)
 * - Toll-free numbers validation (though format may pass)
 *
 * If international support is needed in the future, consider using
 * Google's libphonenumber library instead.
 * ============================================================================
 */
object PhoneUtils {
    internal const val NATIONAL_DIGITS = 10
    internal const val AREA_CODE_DIGITS = 3

    /** Regex to strip non-digit characters (parentheses, dashes, spaces, etc.) */
    private val nonDigitRegex = Regex("\\D")

    private val foreignCountryCode = Regex("""\+\D*[02-9]""")

    /**
     * True for a number with the country code of another country. Some of them, such as Norwegian ones,
     * have ten digits together with that code and would pass as the US number of a stranger.
     */
    fun isForeign(phone: String): Boolean = foreignCountryCode.containsMatchIn(phone)

    /**
     * Normalizes a valid US phone number to E.164 format (+1XXXXXXXXXX).
     * Returns null if the phone number is invalid.
     *
     * NOTE: Only US phone numbers are supported. See class documentation.
     *
     * @param phone The US phone number to normalize (any common format)
     * @return E.164 formatted number (+1XXXXXXXXXX), or null if invalid
     *
     * Examples:
     * - "555-123-4567" -> "+15551234567"
     * - "(555) 123-4567" -> "+15551234567"
     * - "1-555-123-4567" -> "+15551234567"
     * - "123-456-7890" -> null (invalid: area code starts with 1)
     */
    fun normalize(phone: String): String? = if (isValid(phone)) "+1${nationalDigits(phone)}" else null

    /**
     * Validates a US phone number format.
     *
     * NOTE: Only US phone numbers are supported. See class documentation.
     *
     * Validation rules per NANP (North American Numbering Plan):
     * - Must be 10 or 11 digits total
     * - If 11 digits, must start with country code '1'
     * - Area code (NXX): First digit must be 2-9 (N), followed by any two digits (XX)
     * - Exchange code (NXX): First digit must be 2-9 (N), followed by any two digits (XX)
     * - Subscriber number: Any four digits (XXXX)
     *
     * @param phone The phone number to validate (digits, dashes, parentheses, spaces allowed)
     * @return true if valid US phone number format, false otherwise
     *
     * Examples:
     * - "555-123-4567" -> true (valid)
     * - "055-123-4567" -> false (area code starts with 0)
     * - "555-023-4567" -> false (exchange starts with 0)
     * - "+44 20 7946 0958" -> false (UK number, not US)
     * - "+47 22 12 34 56" -> false (Norwegian, although it has ten digits)
     */
    fun isValid(phone: String): Boolean {
        val digits = nationalDigits(phone)

        return !isForeign(phone) &&
            digits.length == NATIONAL_DIGITS &&
            digits[0] in '2'..'9' &&
            digits[AREA_CODE_DIGITS] in '2'..'9'
    }

    /** The digits without the country code 1. No area code starts with 1, so a leading 1 is never part of one. */
    fun nationalDigits(phone: String): String = phone.replace(nonDigitRegex, "").removePrefix("1")

    /** A valid number as (502) 555-0123, which is easier to compare. Anything else comes back as it is. */
    fun format(phone: String): String {
        if (!isValid(phone)) return phone
        val digits = nationalDigits(phone)
        val exchangeEnd = 2 * AREA_CODE_DIGITS
        return "(${digits.take(AREA_CODE_DIGITS)}) ${digits.substring(AREA_CODE_DIGITS, exchangeEnd)}-" +
            digits.substring(exchangeEnd)
    }
}
