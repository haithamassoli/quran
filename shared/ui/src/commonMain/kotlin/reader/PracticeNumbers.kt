package com.haithamassoli.aywabayan.ui.reader

/** Accept Arabic-Indic and Western digits from either platform keyboard. */
internal fun practiceNumber(
    input: CharSequence,
    maximum: Int,
): Int? {
    val digits = input.trim()
    if (digits.length !in 1..MAX_DIGITS || digits.any { !it.isDigit() }) return null
    val number = digits.fold(0) { n, digit -> n * DECIMAL_BASE + digit.digitToInt() }
    return number.takeIf { it in 1..maximum }
}

private const val MAX_DIGITS = 3
private const val DECIMAL_BASE = 10
