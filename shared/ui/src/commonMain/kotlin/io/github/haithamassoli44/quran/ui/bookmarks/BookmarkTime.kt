package io.github.haithamassoli44.quran.ui.bookmarks

import io.github.haithamassoli44.quran.core.text.withArabicIndicDigits
import io.github.haithamassoli44.quran.ui.designsystem.components.formatNumber
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * When a bookmark was placed, as the Ayah app writes it in the row subtitle: the time («٣:١٧ م») when it was
 * placed today, the date («١١/٩/٢٠٢٦», day first) otherwise. Arabic text uses Arabic-Indic digits and keeps
 * the date in day/month/year order inside right-to-left text with right-to-left marks.
 */
internal fun formatPlacedAt(
    placedAt: Instant,
    now: Instant,
    zone: TimeZone,
    arabic: Boolean,
    amLabel: String,
    pmLabel: String,
): String {
    val at = placedAt.toLocalDateTime(zone)

    fun number(value: Int) = formatNumber(value, arabic)
    if (at.date == now.toLocalDateTime(zone).date) {
        val hour = (at.hour % 12).let { if (it == 0) 12 else it }
        val minute =
            at.minute
                .toString()
                .padStart(2, '0')
                .let { if (arabic) it.withArabicIndicDigits() else it }
        return "${number(hour)}:$minute ${if (at.hour < 12) amLabel else pmLabel}"
    }
    val separator = if (arabic) "$RLM/" else "/"
    val day = number(at.day)
    val month = number(at.month.ordinal + 1)
    val year = number(at.year)
    return if (arabic) "$day$separator$month$separator$year" else "$month$separator$day$separator$year"
}

/** U+200F RIGHT-TO-LEFT MARK: keeps «١١/٩/٢٠٢٦» in that order when the bidi algorithm lays it out. */
private const val RLM = "\u200F"
