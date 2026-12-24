package com.haithamassoli.aywabayan.ui.study

import com.haithamassoli.aywabayan.core.study.segmentKey
import com.haithamassoli.aywabayan.core.study.studySegments
import com.haithamassoli.aywabayan.core.tafsirsearch.tafsirPlainText
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The search reads a tafsir with a parser of its own (`tafsirPlainText` in `shared/core`), and the tafsir screen finds
 * what the search found by the key of its segment. The two parsers must therefore cut the same segments: where they do
 * not, a result opens the tafsir at its top. Over a sample of every book of the real pack.
 */
class TafsirSearchPlacesTest {
    @Test
    fun theTafsirScreenHasTheSegmentsTheSearchNames() {
        if (!PackTexts.available()) return
        val raws = PackTexts.texts("SELECT hex(text) FROM tafsir WHERE (ayah_key + book) % $SAMPLE = 0")
        var all = 0
        val missing = mutableListOf<String>()
        for (raw in raws) {
            val plain = tafsirPlainText(raw)
            val shown = studySegmentKeys(raw).toSet()
            val named = studySegments(plain).map { segmentKey(plain.substring(it)) }
            all += named.size
            missing += named.filter { it !in shown }
        }
        println("$all segments in ${raws.size} entries, ${missing.size} not on the tafsir screen")
        assertTrue(all > 0 && missing.size <= all / TOLERATED, "${missing.size} of $all: ${missing.firstOrNull()}")
    }

    private companion object {
        const val SAMPLE = 25

        /** One segment in so many may differ: the parsers disagree on a few broken marks in the texts. */
        const val TOLERATED = 1000
    }
}
