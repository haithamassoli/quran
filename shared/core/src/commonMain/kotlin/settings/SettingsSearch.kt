package com.haithamassoli.aywabayan.core.settings

import com.haithamassoli.aywabayan.core.search.NamedEntry
import com.haithamassoli.aywabayan.core.search.NamedMatch
import com.haithamassoli.aywabayan.core.search.NamedSearch

/** One result the search of Settings can give: a section, or a setting with the names of its choices. */
typealias SettingsEntry<T> = NamedEntry<T>

/** A result, and the option of it that the query named. */
typealias SettingsMatch<T> = NamedMatch<T>

/** The search of Settings: a [NamedSearch] that leaves out the words of a question about a setting. */
class SettingsSearch<T>(
    entries: List<SettingsEntry<T>>,
) {
    private val search = NamedSearch(entries, FILLERS)

    /** The best match first; empty for a query without a letter or digit. */
    fun find(query: String): List<SettingsMatch<T>> = search.find(query)

    private companion object {
        /** Words that phrase a question about a setting instead of naming it. */
        val FILLERS =
            listOf(
                listOf("كيف", "هل", "أين", "وين", "في", "من", "على", "عن", "إلى", "مع", "أريد", "ممكن"),
                listOf("أغير", "تغيير", "غير", "تعديل", "ضبط", "تفعيل", "تشغيل", "إيقاف", "إلغاء"),
                listOf("إعداد", "إعدادات", "خيار", "خيارات"),
            ).flatten()
    }
}
