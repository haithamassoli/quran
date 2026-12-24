package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The page of the text mushaf on screen, for what moves it from outside: the reader's automatic scroll. Each page
 * keeps a list of its own ([TafsirReadingPager]); only the current one, once loaded, is here, never a neighbour the
 * pager lays out beside it. [pager] is the one that holds the lists, which on two panes is not the mushaf's.
 */
@Stable
internal class CurrentTextPage {
    var list by mutableStateOf<LazyListState?>(null)
        internal set
    var pager by mutableStateOf<PagerState?>(null)
        internal set
}
