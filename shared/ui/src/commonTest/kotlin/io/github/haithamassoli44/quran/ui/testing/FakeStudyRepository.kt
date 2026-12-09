package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.data.study.StudyRepository

/** A study database that knows the uthmani text of the ayahs in [texts] and nothing else. */
internal class FakeStudyRepository(
    private val texts: Map<AyahKey, String> = emptyMap(),
) : StudyRepository {
    override suspend fun word(ref: WordRef): WordStudy? = null

    override suspend fun ayah(key: AyahKey): AyahStudy? =
        texts[key]?.let { AyahStudy(key = key, textUthmani = it, irab = null, nozool = null, tajweedNotes = null) }

    override suspend fun tafsirBooks(): List<TafsirBook> = emptyList()

    override suspend fun tafsirs(key: AyahKey): List<TafsirEntry> = emptyList()
}
