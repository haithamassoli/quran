package com.haithamassoli.aywabayan.ui.index

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** The orders of «الملاحظات» and «التظليلات», which share them: a note on a passage is in both. */
internal enum class MarkOrder { NEWEST, MUSHAF, COLOR }

/**
 * This order, or the usual one when it is by colour and nothing is [colored]: all would stand under «بلا لون», in an
 * order the menu does not offer.
 */
internal fun MarkOrder.within(colored: Boolean): MarkOrder =
    if (this == MarkOrder.COLOR && !colored) MarkOrder.NEWEST else this

/** What stands above a group of rows. */
internal sealed interface MarkHeading {
    data class Day(
        val date: LocalDate,
    ) : MarkHeading

    /** `null` for the rows without a colour. */
    data class Highlight(
        val color: AnnotationColor?,
    ) : MarkHeading
}

internal data class MarkGroup<T>(
    /** `null` in the order of the mushaf, which every row shows by itself. */
    val heading: MarkHeading?,
    val rows: List<T>,
)

/** What a row is ordered by. */
internal class MarkPlace(
    val key: AyahKey,
    val updatedAt: Instant,
    val color: AnnotationColor?,
)

/** [rows], which come newest first, in [order]; they stay the newest first within a day, a colour and an ayah. */
internal fun <T> markGroups(
    rows: List<T>,
    order: MarkOrder,
    zone: TimeZone,
    place: (T) -> MarkPlace,
): List<MarkGroup<T>> =
    when (order) {
        MarkOrder.NEWEST -> {
            rows
                .groupBy { place(it).updatedAt.toLocalDateTime(zone).date }
                .map { (date, group) -> MarkGroup(MarkHeading.Day(date), group) }
        }

        MarkOrder.MUSHAF -> {
            listOf(MarkGroup(null, rows.sortedBy { place(it).key }))
        }

        MarkOrder.COLOR -> {
            val colors = rows.groupBy { place(it).color }
            (AnnotationColor.entries + null).mapNotNull { color ->
                colors[color]?.let { MarkGroup(MarkHeading.Highlight(color), it) }
            }
        }
    }
