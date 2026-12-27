@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.listening.Excerpts

/** One selected recitation of the catalog, in plain values as [RecitationInfo]. */
@JsExport
class ExcerptInfo internal constructor(
    excerpt: Excerpt,
) {
    val id = excerpt.id
    val name = excerpt.name
    val person = excerpt.person
    val recording = excerpt.recording
    val surah = excerpt.surah
    val first = excerpt.ayahs.first
    val last = excerpt.ayahs.last
    val url = excerpt.url

    /** In milliseconds. */
    val duration = excerpt.duration.toDouble()

    /** What a search looks in. */
    val searchText = excerpt.searchText

    /**
     * The ayahs in the order heard, and in [starts] when each begins, in milliseconds. One that is repeated is there
     * more than once: a place in the excerpt is an index into these.
     */
    val ayahs = excerpt.marks.map { it.ayah }.toTypedArray()
    val starts = excerpt.marks.map { it.start.toDouble() }.toTypedArray()
}

/** Every selected recitation, in the order they are listed and follow one another. */
@JsExport
fun excerpts(): Array<ExcerptInfo> = Excerpts.all.map(::ExcerptInfo).toTypedArray()
