package com.haithamassoli.aywabayan.ui.bookmarks

import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * When a bookmark was placed, as the Ayah app writes it in the row subtitle: the time («٣:١٧ م») when it was
 * placed today, the date («١١/٩/٢٠٢٦», day first) otherwise. The digits are Arabic-Indic, and right-to-left marks
 * keep the date in day/month/year order inside right-to-left text.
 */
internal fun formatPlacedAt(
    placedAt: Instant,
    now: Instant,
    zone: TimeZone,
    amLabel: String,
    pmLabel: String,
): String {
    val at = placedAt.toLocalDateTime(zone)
    if (at.date == now.toLocalDateTime(zone).date) {
        val hour = (at.hour % 12).let { if (it == 0) 12 else it }
        val minute =
            at.minute
                .toString()
                .padStart(2, '0')
                .withArabicIndicDigits()
        return "${hour.toArabicIndicDigits()}:$minute ${if (at.hour < 12) amLabel else pmLabel}"
    }
    return formatDate(at.date)
}

/** [date] as «١١/٩/٢٠٢٦», day first, kept in that order inside right-to-left text. */
internal fun formatDate(date: LocalDate): String {
    val separator = "$RLM/"
    val day = date.day.toArabicIndicDigits()
    val month = (date.month.ordinal + 1).toArabicIndicDigits()
    val year = date.year.toArabicIndicDigits()
    return "$day$separator$month$separator$year"
}

/** U+200F RIGHT-TO-LEFT MARK: keeps «١١/٩/٢٠٢٦» in that order when the bidi algorithm lays it out. */
private const val RLM = "\u200F"
