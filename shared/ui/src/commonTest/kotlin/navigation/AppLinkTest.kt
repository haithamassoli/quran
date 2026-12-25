package com.haithamassoli.aywabayan.ui.navigation

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.core.links.LinkPlace
import com.haithamassoli.aywabayan.core.links.QuranLink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A widget or a pinned shortcut hands its link back long after it was drawn, possibly to a newer app. */
class AppLinkTest {
    @Test
    fun everyLinkIsFoundAgainByItsId() {
        val links =
            AppShortcut.entries + BookmarkLink(12) + AyahLink(AyahKey(2, 152)) + SessionLink() +
                SessionLink("77:25") + CompareLink(AyahKey(2, 152)) + WeakSpotsLink +
                WebLink(QuranLink(LinkPlace.Ayahs(AyahKey(2, 255), 257), LinkMode.TAFSIR, tafsir = "@irab"))
        assertEquals(links, links.map { AppLink.of(it.id) })
    }

    @Test
    fun aLinkToNothingIsRefusedInsteadOfOpeningSomethingElse() {
        listOf(
            "",
            "bookmark:",
            "bookmark:red",
            "ayah",
            "ayah:2",
            "ayah:2:287",
            "ayah:115:1",
            "compare:2:287",
            "later",
            "https://quran.assoli.site/",
            "https://quran.assoli.site/surah/115",
            "https://example.com/surah/2",
        ).forEach {
            assertNull(AppLink.of(it), it)
        }
    }
}
