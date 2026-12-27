package com.kutchmuslim.enterprise.features.registration

/** Convert decimal numerals from English, Gujarati, etc. into the ASCII digits
 * expected by the registration form and backend. Retain the existing input cap.
 */
internal fun registrationAsciiDigits(input: String, maxDigits: Int): String = buildString {
    input.forEach { character ->
        val digit = Character.digit(character, 10)
        if (digit in 0..9 && length < maxDigits) append('0' + digit)
    }
}

internal fun isEightDigitMemberId(value: String): Boolean =
    value.length == 8 && value.all { it in '0'..'9' }

/** Founder registration is protected by the existing registration/backend policy. */
internal fun isReservedRegistrationMemberId(value: String): Boolean =
    value == "10527658"
