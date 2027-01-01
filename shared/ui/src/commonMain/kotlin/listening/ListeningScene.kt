package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.haithamassoli.aywabayan.core.AyahKey

/** What every arrangement places: the header, the ayahs and the controls, with what they act on. */
internal class ListeningScene(
    val state: ListeningState,
    val controller: ListeningController,
    val picker: RepeatPicker,
    val back: () -> Unit,
    show: (ListeningSheet) -> Unit,
    val close: () -> Unit,
    /** «التلاوات المحفوظة» leads to «إدارة التنزيلات», and back to the sheet it was opened from. */
    val openDownloads: () -> Unit,
    val openRadio: () -> Unit,
    /** Over the header, the ayahs and the controls, which fade away while the scene rests. */
    val veil: Veil,
    val verses: Map<AyahKey, String?>,
    val list: LazyListState,
    val follow: AyahFollow,
    hold: (Int) -> Unit,
) {
    /** Ends the choice of a passage: a sheet may lead to another surah than it is in. */
    val open: (ListeningSheet) -> Unit = {
        picker.draft = null
        show(it)
    }

    /** The passage being chosen, when it is one of the surah in the list. */
    val draft = picker.draft?.takeIf { state.excerpt == null && it.surah == state.key.surah }

    val actions =
        AyahListActions(
            press = { place ->
                val draft = draft
                if (draft != null) picker.draft = draft.reaching(place) else listen(place)
            },
            hold = { if (picker.draft == null) hold(it) },
            comeBack = follow::ask,
            voice = { controller.state.value.place },
        )

    fun listen(place: Int) {
        controller.listenFrom(place)
        follow.ask()
    }
}

/** The list of ayahs as every arrangement shows it, with [ends] and [wayBack] as in [ListeningAyahs]. */
@Composable
internal fun SceneAyahs(
    scene: ListeningScene,
    modifier: Modifier = Modifier,
    sides: Boolean = false,
    ends: Dp? = null,
    wayBack: Boolean = true,
) = with(scene) {
    ListeningAyahs(
        state,
        verses,
        list,
        follow,
        actions,
        veil.modifier.then(modifier),
        gone = veil.gone,
        sides = sides,
        ends = ends,
        chosen = draft?.let { it.from..it.to },
        wayBack = wayBack,
    )
}

/** [sheet] over the whole screen, which stands still behind it. In a pane it leaves the scene in view, and moving. */
@Composable
internal fun SheetOver(
    scene: ListeningScene,
    sheet: ListeningSheet,
) = with(scene) {
    CoverEffect(veil)
    ListeningSheetTheme(state.key.surah) { ListeningOptions(sheet, state, controller, close, openDownloads) }
}

/** The choices of the ayah at [place], which was held. */
@Composable
internal fun ActionsOver(
    scene: ListeningScene,
    place: Int,
    openTafsir: (AyahKey) -> Unit,
    dismiss: () -> Unit,
) = with(scene) {
    CoverEffect(veil)
    val ayah = AyahKey(state.key.surah, state.ayahAt(place))
    // The passage is chosen among the controls, whose pane a sheet may be in.
    val repeat = {
        close()
        picker.draft = RepeatDraft.of(state, ayah.ayah)
    }
    ListeningSheetTheme(state.key.surah) {
        AyahActions(
            ayah,
            listen = { listen(place) },
            repeat = repeat.takeIf { state.excerpt == null },
            openTafsir = { openTafsir(ayah) },
            dismiss,
        )
    }
}

@Composable
private fun CoverEffect(veil: Veil) =
    DisposableEffect(veil) {
        veil.covered = true
        onDispose { veil.covered = false }
    }
