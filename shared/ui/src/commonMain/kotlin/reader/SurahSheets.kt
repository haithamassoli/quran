package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.study.StudyPanelSheet
import com.haithamassoli.aywabayan.ui.study.SurahInfoSheet
import com.haithamassoli.aywabayan.ui.study.panel.StudySegment

/**
 * What a press on a surah's name opens: its card, and from there its study.
 *
 * @param onListen recites a surah from its start; `null` while memorizing.
 */
@Composable
internal fun SurahSheets(
    panels: ReaderPanels,
    onOpenTafsir: (AyahKey) -> Unit,
    onListen: ((AyahKey) -> Unit)?,
    mode: LinkMode,
    place: SheetPlace,
) {
    val request = panels.surah ?: return
    val close = { panels.surah = null }
    val start = AyahKey(request.surah, 1)
    if (request.studied == null) {
        SurahInfoSheet(
            surah = request.surah,
            onDismiss = close,
            onStudy = { panels.surah = request.copy(studied = it) },
            onListen =
                onListen?.let { listen ->
                    {
                        close()
                        listen(start)
                    }
                },
            place = place,
        )
    } else {
        StudyPanelSheet(
            word = WordRef(start, 1),
            page = request.studied,
            onDismiss = close,
            onOpenTafsir = { ayah ->
                close()
                onOpenTafsir(ayah)
            },
            onListen = onListen,
            onSimilar =
                panels.similarOpener()?.let { open ->
                    { ayah ->
                        close()
                        open(ComparisonRequest(request.studied, ayah))
                    }
                },
            mode = mode,
            place = place,
            segment = StudySegment.SURAH,
        )
    }
}
