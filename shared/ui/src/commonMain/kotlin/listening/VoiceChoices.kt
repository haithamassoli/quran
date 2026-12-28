package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.ui.designsystem.components.matching

/** The tabs of the voices, in their order. */
internal enum class VoiceKind { RECITERS, EXCERPTS, FAVORITES }

/** What a search leaves of each tab. */
internal class VoiceMatches(
    val reciters: List<Reciter>,
    val excerpts: List<Excerpt>,
    favorites: ListeningFavorites,
) {
    val starredReciters = reciters.filter { it in favorites }
    val starredExcerpts = excerpts.filter { it in favorites }

    fun count(kind: VoiceKind): Int =
        when (kind) {
            VoiceKind.RECITERS -> reciters.size
            VoiceKind.EXCERPTS -> excerpts.size
            VoiceKind.FAVORITES -> starredReciters.size + starredExcerpts.size
        }

    /** Where to look when [kind] has no match and another tab has some. */
    fun elsewhere(kind: VoiceKind): VoiceKind? =
        listOf(VoiceKind.RECITERS, VoiceKind.EXCERPTS).firstOrNull { it != kind && count(it) > 0 }.takeIf {
            count(kind) ==
                0
        }
}

/** What is typed in the search, the tab shown and what they leave of the voices. */
internal class VoiceChoices(
    val field: TextFieldState,
    val matches: VoiceMatches,
    val kind: VoiceKind,
    val show: (VoiceKind) -> Unit,
    private val opened: List<String>,
    private val open: (List<String>) -> Unit,
) {
    /** Nothing is typed: the list is one to look through, not an answer. */
    val browsing: Boolean get() = this.field.text.isBlank()

    /** The recitations of [person] are shown. All of an answer are. */
    fun isOpen(person: String): Boolean = !browsing || person in opened

    fun toggle(person: String) = open(if (person in opened) opened - person else opened + person)
}

/**
 * Opened on the tab of what is heard, with the recitations of its reciter open. The voice chosen when the list opens
 * leads the reciters and stays there while it is open. A row that loses its star in the favorites stays there too until
 * the tab is left: the next one would move under the finger, and a star taken by mistake could not be given back.
 */
@Composable
internal fun rememberVoiceChoices(state: ListeningState): VoiceChoices {
    val field = rememberTextFieldState()
    val heard = state.excerpt?.excerpt
    var kind by rememberSaveable {
        mutableStateOf(if (heard == null) VoiceKind.RECITERS else VoiceKind.EXCERPTS)
    }
    var opened by rememberSaveable { mutableStateOf(listOfNotNull(heard?.person)) }
    val chosen = remember { state.reciter }
    val starred = remember(kind) { state.favorites }
    val query = field.text.toString()
    val matches =
        remember(query, kind, state.favorites) {
            VoiceMatches(
                reciterOrder(searchReciters(query), chosen),
                searchExcerpts(query),
                if (kind == VoiceKind.FAVORITES) starred + state.favorites else state.favorites,
            )
        }
    return VoiceChoices(field, matches, kind, { kind = it }, opened) { opened = it }
}

/** The selected recitations whose reciter or surah holds every word typed, in their own order. */
internal fun searchExcerpts(query: String): List<Excerpt> = Excerpts.all.matching(query) { it.searchText }
