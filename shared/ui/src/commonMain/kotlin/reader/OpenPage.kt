package com.haithamassoli.aywabayan.ui.reader

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The page the reader rests on, for the screens over it. Not the stored last page: that one is saved a moment later, and
 * a sync puts the page read on another device there while this one stays open. `null` until a page was shown.
 */
internal class OpenPage {
    private val mutablePage = MutableStateFlow<Int?>(null)
    val page: StateFlow<Int?> = mutablePage.asStateFlow()

    fun show(page: Int) {
        mutablePage.value = page
    }
}
