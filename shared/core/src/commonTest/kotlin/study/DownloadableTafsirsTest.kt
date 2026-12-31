package com.haithamassoli.aywabayan.core.study

import kotlin.test.Test
import kotlin.test.assertTrue

class DownloadableTafsirsTest {
    /** The web app lists the books without a word about what a download costs. */
    @Test
    fun noDownloadIsFarLargerThanTheBookItLeaves() {
        for (book in DownloadableTafsirs.all) {
            assertTrue((book.downloadBytes ?: 0) < book.sizeBytes * 2, book.slug)
        }
    }
}
