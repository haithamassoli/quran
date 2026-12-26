package com.haithamassoli.aywabayan.reading

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.haithamassoli.aywabayan.ui.widgets.BookmarkCard
import com.haithamassoli.aywabayan.ui.widgets.DailyAyah
import com.haithamassoli.aywabayan.ui.widgets.WirdDay
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The last delivery of each reading widget, so that one is redrawn at midnight or after a restart without the database.
 * Each list is `null` until its first delivery, which an empty one is not: no bookmark is placed, or no plan is set.
 *
 * Preferences and not a file each: a list and what it depends on are replaced together, in order, and the file is
 * read once per process, in the background as soon as this is made.
 */
internal class ReadingWidgetStore(
    context: Context,
) {
    private val saved = context.getSharedPreferences("reading_widgets", Context.MODE_PRIVATE)

    val bookmarks: List<BookmarkCard>?
        get() =
            saved.read(BOOKMARKS) {
                BookmarkCard(getString(TITLE), getString(COLOR), getString(REFERENCE), getString(LINK))
            }

    val wird: List<WirdDay>?
        get() = saved.read(WIRD) { WirdDay(getInt(DAY), getInt(DONE), getInt(TOTAL), getString(DETAIL)) }

    val ayahs: List<DailyAyah>?
        get() =
            saved.read(AYAHS) {
                DailyAyah(getInt(SURAH), getInt(AYAH), getString(TEXT), getString(REFERENCE), getString(LINK))
            }

    /** The edition of [ayahs], or `null` without one that can be read back. */
    val edition: Int? get() = if (AYAHS in saved) saved.getInt(EDITION, 0) else null

    fun saveBookmarks(cards: List<BookmarkCard>) =
        saved.edit {
            write(
                BOOKMARKS,
                cards,
            ) { put(TITLE, it.title).put(COLOR, it.color).put(REFERENCE, it.reference).put(LINK, it.link) }
        }

    fun saveWird(days: List<WirdDay>) =
        saved.edit {
            write(WIRD, days) { put(DAY, it.day).put(DONE, it.done).put(TOTAL, it.total).put(DETAIL, it.detail) }
        }

    fun saveAyahs(
        edition: Int,
        ayahs: List<DailyAyah>,
    ) = saved.edit {
        putInt(EDITION, edition)
        write(AYAHS, ayahs) {
            put(SURAH, it.surah)
                .put(AYAH, it.ayah)
                .put(TEXT, it.text)
                .put(REFERENCE, it.reference)
                .put(LINK, it.link)
        }
    }

    private companion object {
        const val BOOKMARKS = "bookmarks"
        const val WIRD = "wird"
        const val AYAHS = "ayahs"
        const val EDITION = "edition"
        const val TITLE = "title"
        const val COLOR = "color"
        const val REFERENCE = "reference"
        const val LINK = "link"
        const val DAY = "day"
        const val DONE = "done"
        const val TOTAL = "total"
        const val DETAIL = "detail"
        const val SURAH = "surah"
        const val AYAH = "ayah"
        const val TEXT = "text"
    }
}

/** The list that [write] kept under [key], or `null` without one. */
internal fun <T> SharedPreferences.read(
    key: String,
    item: JSONObject.() -> T,
): List<T>? {
    val json = getString(key, null) ?: return null
    return try {
        val array = JSONArray(json)
        List(array.length()) { array.getJSONObject(it).item() }
    } catch (_: JSONException) {
        // Written by a version that kept it differently. Forgotten, so that the next launch delivers it again.
        edit { remove(key) }
        null
    }
}

internal fun <T> SharedPreferences.Editor.write(
    key: String,
    items: List<T>,
    item: JSONObject.(T) -> JSONObject,
) {
    putString(key, JSONArray(items.map { JSONObject().item(it) }).toString())
}
