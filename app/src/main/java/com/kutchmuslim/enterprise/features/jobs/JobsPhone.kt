package com.kutchmuslim.enterprise.features.jobs

/**
 * Normalizes only Indian mobile numbers that the verified server has supplied.
 * Never guesses a contact number from member IDs, private profile fields or storage.
 */
internal fun verifiedDirectoryMobile(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty() || text.any { !it.isDigit() && it !in "+- ()" }) return null
    val digits = text.filter(Char::isDigit)
    val local = when {
        digits.length == 10 -> digits
        digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
        digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
        else -> return null
    }
    return local.takeIf { it.matches(Regex("[6-9][0-9]{9}")) }
}
