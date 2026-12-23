package com.haithamassoli.aywabayan.core.text

/** Returns this text with Arabic-Indic (`٠-٩`) and Eastern Arabic-Indic (`۰-۹`) digits replaced by `0-9`. */
internal fun String.withAsciiDigits(): String {
    if (none { it in '٠'..'٩' || it in '۰'..'۹' }) return this
    return buildString(length) {
        for (ch in this@withAsciiDigits) {
            append(
                when (ch) {
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    else -> ch
                },
            )
        }
    }
}

private const val MAX_DIGITS = 4

/** Parses a plain, unsigned decimal number of at most [MAX_DIGITS] ASCII digits. */
internal fun String.toSmallIntOrNull(): Int? {
    if (isEmpty() || length > MAX_DIGITS || any { it !in '0'..'9' }) return null
    return toInt()
}

/** Formats [this] with Arabic-Indic digits, e.g. `286` → `٢٨٦`, as the mushaf and the Ayah app print numbers. */
fun Int.toArabicIndicDigits(): String = toString().withArabicIndicDigits()

/** Returns this text with the ASCII digits `0-9` replaced by Arabic-Indic digits (`٠-٩`); other text is kept. */
fun String.withArabicIndicDigits(): String = map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
