package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook.FootnoteMark

/** Where [body] refers to the footnote [number], from [from] on. */
internal fun findMark(
    body: String,
    number: Int,
    from: Int,
    mark: FootnoteMark,
): IntRange? {
    findNumber(body, number, from, LINK, LINK)?.let { return it }
    return when (mark) {
        FootnoteMark.Guillemets -> findNumber(body, number, from, '«', '»')
        FootnoteMark.Parentheses -> findOutsideQuote(body, number, from)
        FootnoteMark.BareDigits -> findBareNumber(body, number, from)
    }
}

/** An ayah has its number in brackets too, so a mark outside a quotation goes before one inside. */
private fun findOutsideQuote(
    body: String,
    number: Int,
    from: Int,
): IntRange? {
    val first = findNumber(body, number, from, '(', ')')
    return generateSequence(first) { findNumber(body, number, it.last + 1, '(', ')') }
        .firstOrNull { endOfQuote(body, it.first, QUOTE_OPEN, QUOTE_CLOSE) == null } ?: first
}

private fun findNumber(
    body: String,
    number: Int,
    from: Int,
    open: Char,
    close: Char,
): IntRange? {
    var at = body.indexOf(open, from)
    while (at >= 0) {
        val end = numberEnd(body, at + 1, number)
        if (end > 0 && end < body.length && body[end] == close) return at..end
        at = body.indexOf(open, at + 1)
    }
    return null
}

/** A digit right behind a word, as in `السفك٦`: not the number of an ayah, `(٣٠)`, nor of a list, `١-`. */
private fun findBareNumber(
    body: String,
    number: Int,
    from: Int,
): IntRange? {
    for (at in maxOf(from, 1) until body.length) {
        if (digitOf(body[at]) == null || !body[at - 1].isFootnoted()) continue
        val end = numberEnd(body, at, number)
        if (end > 0 && isBehindMark(body.getOrNull(end))) return at until end
    }
    return null
}

private fun isBehindMark(next: Char?): Boolean = next == null || (next !in "-/)" && digitOf(next) == null)

private fun Char.isFootnoted(): Boolean =
    isLetter() || this in '\u064B'..'\u0652' || this in "﴾»}.،:؟!\"" || this == '\uFDFA'

/** Where [number] ends when it is written at [at], or -1. */
private fun numberEnd(
    text: String,
    at: Int,
    number: Int,
): Int {
    var i = at
    var value = 0
    while (i < text.length && i - at < MAX_DIGITS) {
        value = value * RADIX + (digitOf(text[i]) ?: break)
        i++
    }
    return if (i > at && value == number) i else -1
}

internal fun number(digits: String): Int = digits.fold(0) { value, digit -> value * RADIX + (digitOf(digit) ?: 0) }

private fun digitOf(char: Char): Int? =
    when (char) {
        in '0'..'9' -> char - '0'
        in '٠'..'٩' -> char - '٠'
        else -> null
    }

private const val MAX_DIGITS = 3
private const val RADIX = 10
