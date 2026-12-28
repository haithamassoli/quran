package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.ui.designsystem.components.matching

/** What the list of the voices shows: the reciters and the selected recitations have one search. */
internal enum class VoiceKind { ALL, RECITERS, EXCERPTS }

/** What is typed in the search and which kind is asked for, and what they leave of each. */
internal class VoiceChoices(
    val field: TextFieldState,
    val kind: MutableState<VoiceKind>,
    val reciters: List<Reciter>,
    val excerpts: List<Excerpt>,
    /** Those shown before any is searched for: the one being heard as the list opened, and the first of the others. */
    val offered: List<Excerpt>,
    /** Nothing of the kind asked for matches, but something of the other does. */
    val elsewhere: Boolean,
) {
    /** Nothing is typed: the list is one to look through, not an answer. */
    val browsing: Boolean get() = this.field.text.isBlank()
}

/** The voice chosen and the excerpt heard when the list opens lead it, and stay there while it is open. */
@Composable
internal fun rememberVoiceChoices(
    chosen: Reciter,
    heard: Excerpt?,
): VoiceChoices {
    val field = rememberTextFieldState()
    val kind = rememberSaveable { mutableStateOf(VoiceKind.ALL) }
    val opened = remember { chosen }
    val offered = remember { Excerpts.all.sortedBy { it != heard }.take(OFFERED) }
    val query = field.text.toString()
    val shown = kind.value
    return remember(query, shown) {
        val reciters = reciterOrder(searchReciters(query), opened)
        val excerpts = searchExcerpts(query)
        VoiceChoices(
            field,
            kind,
            if (shown == VoiceKind.EXCERPTS) emptyList() else reciters,
            if (shown == VoiceKind.RECITERS) emptyList() else excerpts,
            offered,
            elsewhere =
                when (shown) {
                    VoiceKind.ALL -> false
                    VoiceKind.RECITERS -> reciters.isEmpty() && excerpts.isNotEmpty()
                    VoiceKind.EXCERPTS -> excerpts.isEmpty() && reciters.isNotEmpty()
                },
        )
    }
}

private const val OFFERED = 3

/** The selected recitations whose reciter or surah holds every word typed, in their own order. */
internal fun searchExcerpts(query: String): List<Excerpt> = Excerpts.all.matching(query) { it.searchText }
