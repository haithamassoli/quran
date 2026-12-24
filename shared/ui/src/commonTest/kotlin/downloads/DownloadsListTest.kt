package com.haithamassoli.aywabayan.ui.downloads

import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import kotlin.test.Test
import kotlin.test.assertEquals

class DownloadsListTest {
    private val books = DownloadableTafsirs.all.map { it to TafsirDownloadState.NotDownloaded }

    private fun find(query: String) = filterTafsirs(books, query).map { (book, _) -> book.slug }

    @Test
    fun theBooksFollowTheirCategoriesAndASearchPutsTheBestMatchFirst() {
        assertEquals(books.size, find("").size)
        assertEquals(listOf("moyassar", "saadi", "aysar-jazairi"), find(" ").take(3))
        // As the author line has it, and as it is said alone.
        assertEquals(listOf("bahr-muhit"), find("لأبي حيان"))
        assertEquals(listOf("bahr-muhit"), find("أبو حيان"))
    }
}
