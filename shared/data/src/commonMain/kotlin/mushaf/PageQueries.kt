package io.github.haithamassoli44.quran.data.mushaf

import androidx.sqlite.SQLiteConnection
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.AyahMarker
import io.github.haithamassoli44.quran.core.mushaf.AyahSegment
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.LineType
import io.github.haithamassoli44.quran.core.mushaf.MushafLine
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.PageAyah
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.QuarterStart
import io.github.haithamassoli44.quran.core.mushaf.SurahHeaderFrame
import io.github.haithamassoli44.quran.core.mushaf.WordBox
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.data.sqlite.ayahKeyOf
import io.github.haithamassoli44.quran.data.sqlite.getIntOrNull
import io.github.haithamassoli44.quran.data.sqlite.query
import io.github.haithamassoli44.quran.data.sqlite.queryFirst

/**
 * Builds page [number] from quran-core.db with one query per table. Each one is a range on the table's
 * `(page, …)` primary key or `page` index, already ordered the way [MushafPage] lists things, so the rows only
 * need grouping. [juzs] and [quarters] are the cached index lists the header and footer titles come from.
 */
internal fun SQLiteConnection.loadPage(
    number: Int,
    juzs: List<JuzEntry>,
    quarters: List<QuarterEntry>,
): MushafPage {
    val header =
        queryFirst("SELECT juz, quarter, header_surahs FROM page WHERE page = ?", { bindInt(1, number) }) {
            PageRow(juz = getInt(0), quarter = getIntOrNull(1), headerSurahs = getText(2))
        } ?: error("Page $number is not in the database")
    val juz = juzs.single { it.number == header.juz }
    val startingQuarter =
        header.quarter?.let { quarter -> QuarterStart(quarter, quarters.single { it.number == quarter }.title) }

    return MushafPage(
        number = number,
        juz = juz.number,
        juzTitle = juz.title,
        headerSurahs = header.headerSurahs.split(',').map { it.trim().toInt() },
        startingQuarter = startingQuarter,
        lines = loadLines(number),
        ayahs = loadAyahs(number),
        markers = loadMarkers(number),
        surahHeaders = loadSurahHeaders(number),
    )
}

private class PageRow(
    val juz: Int,
    val quarter: Int?,
    val headerSurahs: String,
)

private fun SQLiteConnection.loadLines(page: Int): List<MushafLine> {
    val wordsByLine =
        query(
            "SELECT line, surah, ayah, word, left, right FROM word_box WHERE page = ? ORDER BY line, pos",
            { bindInt(1, page) },
        ) {
            getInt(0) to
                WordBox(
                    word = WordRef(AyahKey(getInt(1), getInt(2)), getInt(3)),
                    left = getDouble(4).toFloat(),
                    right = getDouble(5).toFloat(),
                )
        }.groupBy(keySelector = { it.first }, valueTransform = { it.second })

    return query("SELECT line, type, is_empty FROM page_line WHERE page = ? ORDER BY line", { bindInt(1, page) }) {
        val line = getInt(0)
        MushafLine(
            number = line,
            type = lineType(getInt(1)),
            isEmpty = getBoolean(2),
            words = wordsByLine[line].orEmpty(),
        )
    }
}

/** `page_line.type`: 1 surah header, 2 basmala, 3 text. */
private fun lineType(value: Int): LineType =
    when (value) {
        1 -> LineType.SURAH_HEADER
        2 -> LineType.BASMALA
        3 -> LineType.TEXT
        else -> error("Unknown page_line.type $value")
    }

private fun SQLiteConnection.loadAyahs(page: Int): List<PageAyah> {
    // The join reads `ayah.section` by rowid; ayah keys grow in reading order, so ordering by key is reading order.
    val rows =
        query(
            "SELECT r.ayah_key, a.section, r.line, r.left, r.right FROM ayah_rect r " +
                "JOIN ayah a ON a.ayah_key = r.ayah_key WHERE r.page = ? ORDER BY r.ayah_key, r.line",
            { bindInt(1, page) },
        ) {
            SegmentRow(
                ayahKey = getInt(0),
                section = getInt(1),
                segment = AyahSegment(line = getInt(2), left = getDouble(3).toFloat(), right = getDouble(4).toFloat()),
            )
        }
    return rows.groupBy { it.ayahKey }.map { (ayahKey, segments) ->
        PageAyah(key = ayahKeyOf(ayahKey), section = segments.first().section, segments = segments.map { it.segment })
    }
}

private class SegmentRow(
    val ayahKey: Int,
    val section: Int,
    val segment: AyahSegment,
)

private fun SQLiteConnection.loadMarkers(page: Int): List<AyahMarker> =
    query(
        "SELECT ayah_key, line, center_x, center_y FROM ayah_marker WHERE page = ? ORDER BY ayah_key",
        { bindInt(1, page) },
    ) {
        AyahMarker(
            ayah = ayahKeyOf(getInt(0)),
            line = getInt(1),
            centerX = getDouble(2).toFloat(),
            centerY = getDouble(3).toFloat(),
        )
    }

private fun SQLiteConnection.loadSurahHeaders(page: Int): List<SurahHeaderFrame> =
    query("SELECT surah, line, center_y FROM surah_header WHERE page = ? ORDER BY line", { bindInt(1, page) }) {
        SurahHeaderFrame(surah = getInt(0), line = getInt(1), centerY = getDouble(2).toFloat())
    }
