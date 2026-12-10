package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * State of the tafsir picker: which tafsirs the tafsir mode shows under each ayah, and in which order, or the
 * Quran text alone.
 *
 * The screen keeps its own copy of the choice once it is read, so that a change shows without a round trip
 * through the settings file. Every change is saved at once. A drag is not a change until it ends: the screen
 * moves the row itself while the finger is down and hands the final order to [reorder].
 */
internal class TafsirPickerViewModel(
    private val reader: TafsirChoiceReader,
) : ViewModel() {
    // One read of the books for the first selection and the state both.
    private val choices = reader.choices.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    /** The chosen ids as this screen has them, including books that are not on the device; `null` until read. */
    private val selectedIds = MutableStateFlow<List<String>?>(null)

    private val quranTextOnly = MutableStateFlow(false)

    /** `null` until the books and the selection have been read. */
    val state: StateFlow<TafsirChoices?> =
        combine(choices, selectedIds.filterNotNull(), quranTextOnly) { choices, ids, quranTextOnly ->
            choices.copy(selectedIds = ids, quranTextOnly = quranTextOnly)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    init {
        viewModelScope.launch {
            val first = choices.first()
            quranTextOnly.value = first.quranTextOnly
            selectedIds.value = first.selectedIds
        }
    }

    /**
     * Adds [id] at the end of the chosen tafsirs, or removes it. While the Quran text is chosen, a tap on a tafsir
     * brings the tafsirs back instead, with [id] among them: unticking a tafsir the reader cannot see would only
     * puzzle them.
     */
    fun toggle(id: String) {
        if (quranTextOnly.value) {
            quranTextOnly.value = false
            selectedIds.update { ids -> ids?.let { if (id in it) it else it + id } }
        } else {
            selectedIds.update { ids -> ids?.let { if (id in it) it - id else it + id } }
        }
        save()
    }

    /** Shows the Quran text alone, or the chosen tafsirs again; the chosen tafsirs and their order are kept. */
    fun toggleQuranText() {
        if (selectedIds.value == null) return
        quranTextOnly.update { !it }
        save()
    }

    /**
     * Puts the chosen tafsirs that are shown in [shownOrder], the order a drag left them in. Ignored when it does
     * not name the chosen tafsirs the screen shows, as when a tafsir was ticked during the drag.
     */
    fun reorder(shownOrder: List<String>) {
        if (shownOrder.toSet() != shownIds().toSet()) return
        selectedIds.update { it?.reordered(shownOrder) }
        save()
    }

    /**
     * Moves [id] [offset] places up (negative) or down among the chosen tafsirs that are shown: the accessibility
     * actions that stand in for a drag.
     */
    fun moveBy(
        id: String,
        offset: Int,
    ) {
        val shown = shownIds().toMutableList()
        val index = shown.indexOf(id)
        if (index < 0 || index + offset !in shown.indices) return
        shown.add(index + offset, shown.removeAt(index))
        reorder(shown)
    }

    /** The chosen tafsirs on the screen, without those that are not on the device. */
    private fun shownIds(): List<String> =
        state.value
            ?.selected
            .orEmpty()
            .map { it.id }

    private fun save() {
        val ids = selectedIds.value ?: return
        val quranTextOnly = quranTextOnly.value
        viewModelScope.launch { reader.save(ids, quranTextOnly) }
    }
}
