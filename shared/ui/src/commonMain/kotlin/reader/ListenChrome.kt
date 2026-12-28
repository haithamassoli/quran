package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.SystemBack
import com.haithamassoli.aywabayan.ui.designsystem.edgedBelow
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_tune
import com.haithamassoli.aywabayan.ui.resources.listen_close
import com.haithamassoli.aywabayan.ui.resources.listen_edit
import com.haithamassoli.aywabayan.ui.resources.listen_passage
import com.haithamassoli.aywabayan.ui.resources.listen_passage_one
import com.haithamassoli.aywabayan.ui.resources.listen_title
import com.haithamassoli.aywabayan.ui.resources.practice_page
import org.jetbrains.compose.resources.stringResource

/**
 * «استمع وردّد» in the place of all the controls of the memorization, for the shape of the window: a row over the page
 * and a dock under it on a phone held upright, both in the panel beside the page of two panes, both below the fold in
 * the tabletop pose. What it is about lives in [ListenPractice], so turning or folding the device only moves it, and the
 * ayah that plays goes on. The sheets are above the three shapes for the same reason.
 *
 * @param recite what the end leads to: it closes the listening too.
 */
@Composable
internal fun BoxScope.ListenChrome(
    practice: Memorization,
    layout: PracticeLayout,
    navigate: (Int) -> Unit,
    recite: (Passage) -> Unit,
) {
    val listen = practice.listen
    var sheet by rememberSaveable { mutableStateOf<ListenSheet?>(null) }
    SystemBack { if (listen.session == null) listen.close(practice) else listen.change() }
    listen.session?.let { ListenSound(it) }
    val top: @Composable (Modifier) -> Unit = { ListenTopRow(practice, navigate, it) }
    val dock: @Composable (Modifier) -> Unit = { modifier ->
        key(listen.stage) {
            ListenDock(listen, { sheet = it }, modifier.fadesIn(BarRise), recite)
        }
    }
    when (layout) {
        PracticeLayout.Rows -> {
            ListenRows(listen.view, top, dock)
        }

        is PracticeLayout.Panes -> {
            PanelBesidePage(layout.panel(railEdges().left), Modifier.fadesIn()) {
                top(Modifier)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { dock(Modifier) }
            }
        }

        is PracticeLayout.Tabletop -> {
            PracticeBelowFold(layout, Modifier.fadesIn()) {
                top(Modifier.widthIn(max = MaxPracticeWidth))
                Box(
                    Modifier
                        .weight(1f)
                        .widthIn(max = MaxPracticeWidth)
                        .windowInsetsPadding(WindowInsets.stableNavigationBars)
                        .padding(horizontal = FloatingBarMargin)
                        .padding(bottom = FloatingBarMargin),
                    contentAlignment = Alignment.BottomCenter,
                ) { dock(Modifier) }
            }
        }
    }
    val close = { sheet = null }
    when (sheet) {
        null -> {}

        ListenSheet.PASSAGE -> {
            ListenPassageSheet(listen.passage, close) {
                close()
                listen.choose(it)
            }
        }

        ListenSheet.RECITERS -> {
            ListenRecitersSheet(listen.options.reciter, close) {
                close()
                listen.options = listen.options.copy(reciter = it)
            }
        }
    }
}

/** What the setup opens over itself. */
internal enum class ListenSheet { PASSAGE, RECITERS }

/** On a phone held upright the row and the dock stand over the page, which slides clear of them ([ListenView]). */
@Composable
private fun BoxScope.ListenRows(
    view: ListenView,
    top: @Composable (Modifier) -> Unit,
    dock: @Composable (Modifier) -> Unit,
) {
    DisposableEffect(view) { onDispose(view::uncover) }
    Box(
        Modifier.align(Alignment.TopCenter).onGloballyPositioned {
            view.clearTop = it.positionInRoot().y + it.size.height
        },
    ) {
        top(
            Modifier
                .fadesIn()
                .background(AyWaBayanThemeTokens.colors.quranBars)
                .edgedBelow()
                .windowInsetsPadding(WindowInsets.stableStatusBars),
        )
    }
    // At a large text size the dock scrolls rather than take the page away.
    val highest = LocalWindowShape.current.size.height * DOCK_SHARE
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .widthIn(max = MaxPracticeWidth)
            .windowInsetsPadding(WindowInsets.stableNavigationBars)
            .padding(start = FloatingBarMargin, end = FloatingBarMargin, bottom = FloatingBarMargin)
            .heightIn(max = highest)
            .onGloballyPositioned { view.clearBottom = it.positionInRoot().y },
    ) {
        Box(Modifier.floatingBar().padding(DockPadding)) { dock(Modifier) }
    }
}

/**
 * ✕ closes the listening at any time. While the passage is chosen the two arrows turn the page, as a swipe does, for a
 * passage that goes on to the next one. Later the other button goes back to the passage, whose name is then the title.
 */
@Composable
private fun ListenTopRow(
    practice: Memorization,
    navigate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listen = practice.listen
    val tint = AyWaBayanThemeTokens.colors.secondaryText
    val choosing = listen.stage == ListenPractice.Stage.CHOOSING
    Row(
        modifier
            .fillMaxWidth()
            .consumeTaps()
            .height(practiceTopHeight())
            .padding(horizontal = 4.dp, vertical = PracticeTopPadding),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockIcon(
            Res.drawable.ic_study_close,
            stringResource(Res.string.listen_close),
            { listen.close(practice) },
            tint,
        )
        if (choosing) TurnPage(next = false, enabled = practice.page > 1) { navigate(practice.page - 1) }
        val title = if (choosing) stringResource(Res.string.listen_title) else passageName(listen.passage)
        // The page prints its number, which a screen reader cannot read off it.
        val page = stringResource(Res.string.practice_page, practice.page.toArabicIndicDigits())
        Text(
            title,
            Modifier.weight(1f).semantics {
                heading()
                if (choosing) contentDescription = "$title، $page"
            },
            color = AyWaBayanThemeTokens.colors.text,
            style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (choosing) {
            TurnPage(next = true, enabled = practice.page < Mushaf.PAGE_COUNT) { navigate(practice.page + 1) }
            // As wide as ✕, so that the title stands in the middle; in large text the title needs the room.
            if (!largeText()) Spacer(Modifier.size(48.dp))
        } else {
            val edit = stringResource(Res.string.listen_edit)
            DockIcon(Res.drawable.ic_tune, edit, listen::change, tint)
        }
    }
}

/** «الكهف ٥٤ – ٥٦». */
@Composable
internal fun passageName(passage: Passage): String {
    val surah = passage.at(PassageEnd.FROM).surahInfo.nameArabic
    val from = passage.from.toArabicIndicDigits()
    return if (passage.from == passage.to) {
        stringResource(Res.string.listen_passage_one, surah, from)
    } else {
        stringResource(Res.string.listen_passage, surah, from, passage.to.toArabicIndicDigits())
    }
}

@Composable
private fun ListenDock(
    listen: ListenPractice,
    open: (ListenSheet) -> Unit,
    modifier: Modifier = Modifier,
    recite: (Passage) -> Unit,
) {
    val session = listen.session
    when {
        session == null -> ListenSetup(listen, open, modifier)
        session.step == null -> ListenEnd(listen, session, recite, modifier)
        else -> ListenPlayer(session, modifier)
    }
}

private val DockPadding = 14.dp

/** The most of the window the dock takes: at least a few lines stay in sight above it. */
private const val DOCK_SHARE = 0.56f
