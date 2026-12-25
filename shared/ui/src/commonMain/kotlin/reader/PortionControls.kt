package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.annotations.passage
import com.haithamassoli.aywabayan.ui.designsystem.edged
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.HifzStep
import com.haithamassoli.aywabayan.ui.hifz.SessionActions
import com.haithamassoli.aywabayan.ui.hifz.SessionPanel
import com.haithamassoli.aywabayan.ui.hifz.SessionTop
import com.haithamassoli.aywabayan.ui.hifz.rememberHifzStep

/*
 * The controls of the memorization while today's portion of «حفظي» is recited: in the place of the usual ones, in each
 * layout of [PracticeChrome].
 */

internal fun portionActions(
    portion: HifzStep,
    practice: Memorization,
    engine: Reciter,
    sheets: PracticeSheetState,
) = SessionActions(
    recite = { portion.passage?.let { practice.recitation.recite(engine, it) } },
    listen = { sheets.tool = PracticeTool.LISTEN },
    compare = { practice.compare(it) },
)

/** On a phone held upright: where the reader is over the page, and how it went under it. Both stay. */
@Composable
internal fun PortionOverPage(
    practice: Memorization,
    portion: HifzStep,
    actions: SessionActions,
    modifier: Modifier = Modifier,
) {
    // The box takes no touches itself, so the page between the two bars still does.
    Box(modifier.fillMaxSize()) {
        SessionTop(
            portion,
            practice,
            Modifier.align(Alignment.TopCenter).consumeTaps().windowInsetsPadding(WindowInsets.stableStatusBars),
        )
        if (practice.recitation.active) {
            RecitationBar(
                practice.recitation,
                Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = MaxPracticeWidth)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.stableNavigationBars)
                    .padding(start = FloatingBarMargin, end = FloatingBarMargin, bottom = FloatingBarMargin)
                    .fadesIn(BarRise),
            )
        } else {
            GradesUnderPage(practice, portion, actions)
        }
    }
}

@Composable
private fun BoxScope.GradesUnderPage(
    practice: Memorization,
    portion: HifzStep,
    actions: SessionActions,
) {
    val density = LocalDensity.current
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(AyWaBayanThemeTokens.colors.quranBars, PanelTop)
            .edged(PanelTop)
            .consumeTaps()
            .windowInsetsPadding(WindowInsets.stableNavigationBars)
            // Measured, since the answers wrap in large text, and only here: a take's bar must not resize the page.
            .onSizeChanged { portion.session.panelHeight = with(density) { it.height.toDp() } },
        contentAlignment = Alignment.TopCenter,
    ) {
        SessionPanel(portion, practice, actions, Modifier.widthIn(max = MaxPracticeWidth).padding(12.dp))
    }
}

/** Beside the page or below the fold: the same rows in one column. */
@Composable
internal fun PortionColumn(
    practice: Memorization,
    portion: HifzStep,
    actions: SessionActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SessionTop(portion, practice)
        if (practice.recitation.active) {
            RecitationCard(practice.recitation)
        } else {
            SessionPanel(portion, practice, actions)
        }
    }
}

/** The portion of «حفظي» over the page, while one is recited. */
@Composable
internal fun rememberPortion(
    panels: ReaderPanels,
    practice: Memorization?,
    navigate: (Int) -> Unit,
    leave: () -> Unit,
): HifzStep? =
    if (practice != null && panels.hifz.open) rememberHifzStep(panels.hifz, practice, navigate, leave) else null

/** What Back closes: the portion under everything but the search. */
internal fun ReaderPanels.backFrom(leaveHifz: () -> Unit): (() -> Unit)? =
    if (hifz.open && !searching) leaveHifz else back

private val PanelTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
