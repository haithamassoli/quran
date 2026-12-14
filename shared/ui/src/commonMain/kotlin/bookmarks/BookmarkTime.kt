package com.haithamassoli.aywabayan.ui.bookmarks

import com.haithamassoli.aywabayan.ui.designsystem.clockLabel
import com.haithamassoli.aywabayan.ui.designsystem.displayNumber
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * When a bookmark was placed, as the Ayah app writes it in the row subtitle: the time («٣:١٧ م») when it was
 * placed today, the date («١١/٩/٢٠٢٦», day first) otherwise. Right-to-left marks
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
        return at.time.clockLabel(amLabel, pmLabel)
    }
    val separator = "$RLM/"
    val day = at.day.displayNumber()
    val month = (at.month.ordinal + 1).displayNumber()
    val year = at.year.displayNumber()
    return "$day$separator$month$separator$year"
}

/** U+200F RIGHT-TO-LEFT MARK: keeps «١١/٩/٢٠٢٦» in that order when the bidi algorithm lays it out. */
private const val RLM = "\u200F"
