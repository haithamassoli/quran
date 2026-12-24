package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.study_back
import com.haithamassoli.aywabayan.ui.resources.study_close
import com.haithamassoli.aywabayan.ui.resources.study_forward
import com.haithamassoli.aywabayan.ui.resources.study_page_caption
import com.haithamassoli.aywabayan.ui.resources.study_segment_ayah
import com.haithamassoli.aywabayan.ui.resources.study_segment_page
import com.haithamassoli.aywabayan.ui.resources.study_segment_surah
import com.haithamassoli.aywabayan.ui.resources.study_segment_word
import com.haithamassoli.aywabayan.ui.resources.study_surah_caption
import com.haithamassoli.aywabayan.ui.resources.study_unavailable
import com.haithamassoli.aywabayan.ui.study.StudyPanelSheet
import com.haithamassoli.aywabayan.ui.study.StudyTabRow
import com.haithamassoli.aywabayan.ui.study.StudyTextBlock
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What the study panel's controls do; implemented by [StudyPanelViewModel]. */
internal interface StudyPanelActions {
    fun selectSegment(segment: StudySegment)

    fun selectWordTab(tab: WordTab)

    fun selectAyahTab(tab: AyahTab)

    fun selectTafsirBook(book: Int)

    fun selectIrabSource(source: IrabSource)

    fun selectSurahTab(tab: SurahTab)

    fun selectAyahCountBook(book: AyahCountBook)

    fun togglePlayback()

    fun goBack()

    fun goForward()
}

/**
 * The body of [StudyPanelSheet], the Surah app's study panel in the Ayah design system: a segmented control
 * (الكلمة، الآية، الصفحة، علوم السورة), a caption naming what is studied, the segment's tabs, the scrolling text of
 * the selected tab, and a toolbar that steps to the previous or next word, ayah, page or surah. In الكلمة and الآية
 * the caption is the ayah's bar ([PanelAyahBar]) when [ayahActions] are given; the page and the surah have no single
 * ayah to act on, so they keep the plain caption.
 *
 * The panel keeps a fixed height, so switching tabs does not resize the sheet.
 */
@Composable
internal fun ColumnScope.StudyPanelContent(
    state: StudyPanelUiState,
    playback: PlaybackState,
    actions: StudyPanelActions,
    onClose: () -> Unit,
    ayahActions: PanelAyahActions? = null,
) {
    Column(Modifier.fillMaxWidth().fillMaxHeight(PANEL_HEIGHT_FRACTION)) {
        Spacer(Modifier.height(16.dp))
        ConnectedChoices(
            modifier = Modifier.padding(horizontal = 16.dp),
            labels = StudySegment.entries.map { stringResource(it.title) },
            selectedIndex = state.segment.ordinal,
            onSelect = { actions.selectSegment(StudySegment.entries[it]) },
        )
        val aboutTheAyah = state.segment == StudySegment.WORD || state.segment == StudySegment.AYAH
        if (aboutTheAyah && ayahActions != null) {
            PanelAyahBar(state.focus.ayah, ayahActions, Modifier.padding(top = 8.dp))
        } else {
            Text(
                text = caption(state),
                fontSize = 14.sp,
                color = AyWaBayanThemeTokens.colors.tint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp, start = 16.dp, end = 16.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth().fadesInOn(state.segment)) {
            when (state.segment) {
                StudySegment.WORD -> WordSegment(state.word, playback, actions)
                StudySegment.AYAH -> AyahSegment(state.ayah, actions)
                StudySegment.PAGE -> PageSegment(state.page)
                StudySegment.SURAH -> SurahSegment(state.surah, actions)
            }
        }
        PanelToolbar(state, actions, onClose)
    }
}

/** «البلد: ١» for a word or ayah, «الصفحة ٥٩٤», «سورة البلد». */
@Composable
private fun caption(state: StudyPanelUiState): String {
    val ayah = state.focus.ayah
    return when (state.segment) {
        StudySegment.WORD, StudySegment.AYAH -> {
            ayah.arabicReference()
        }

        StudySegment.PAGE -> {
            stringResource(Res.string.study_page_caption, state.focus.page.toArabicIndicDigits())
        }

        StudySegment.SURAH -> {
            stringResource(Res.string.study_surah_caption, ayah.surahInfo.nameArabic)
        }
    }
}

/**
 * The tab row of a segment over its scrolling body. [loadable] decides between a spinner, a message, and
 * [content]; tabs are only shown when there is content.
 */
@Composable
internal fun <T> SegmentBody(
    loadable: Loadable<T>,
    tabs: @Composable (T) -> List<String>,
    selectedTab: (T) -> Int,
    onSelectTab: (T, Int) -> Unit,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    SegmentFrame(loadable, tabs, selectedTab, onSelectTab) { value -> ScrollingBody { content(value) } }
}

/** A segment's texts one under the other, all laid out at once: for all but the downloaded tafsirs, which run long. */
@Composable
internal fun ScrollingBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** [SegmentBody] with a [body] that scrolls by itself. */
@Composable
internal fun <T> SegmentFrame(
    loadable: Loadable<T>,
    tabs: @Composable (T) -> List<String>,
    selectedTab: (T) -> Int,
    onSelectTab: (T, Int) -> Unit,
    body: @Composable (T) -> Unit,
) {
    when (loadable) {
        Loadable.Loading -> {
            Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
                LoadingIndicator(color = AyWaBayanThemeTokens.colors.tint)
            }
        }

        Loadable.Unavailable -> {
            PanelMessage(stringResource(Res.string.study_unavailable))
        }

        is Loadable.Ready -> {
            val value = loadable.value
            val titles = tabs(value)
            Column(Modifier.fillMaxWidth()) {
                if (titles.isNotEmpty()) {
                    StudyTabRow(titles, selectedTab(value), onSelect = { onSelectTab(value, it) })
                }
                // A new scroll position whenever what is shown changes (tab, chip, word, page): a long tafsir must not
                // open the next text half-way down. [value] holds the content and the choices, so it is the key.
                Box(Modifier.fadesInOn(value).fillMaxWidth()) { key(value) { body(value) } }
            }
        }
    }
}

/** A message in place of a segment's content. */
@Composable
internal fun PanelMessage(text: String) {
    Text(
        text = text,
        fontSize = 16.sp,
        color = AyWaBayanThemeTokens.colors.secondaryText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    )
}

/** Study text in a card; nothing when [text] is `null`. */
@Composable
internal fun TextCard(text: String?) {
    if (text == null) return
    GroupedCard { StudyTextBlock(text, Modifier.padding(16.dp)) }
}

/**
 * Previous and next for the open segment (the chevrons follow the reading direction, so "next" points left in
 * Arabic) and close at the other end.
 */
@Composable
private fun PanelToolbar(
    state: StudyPanelUiState,
    actions: StudyPanelActions,
    onClose: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    CardDivider()
    Row(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            shapes = IconButtonDefaults.shapes(),
            onClick = actions::goBack,
            enabled = state.canGoBack,
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_study_chevron),
                contentDescription = stringResource(Res.string.study_back),
                tint = if (state.canGoBack) colors.tint else colors.tertiaryText,
                modifier = Modifier.mirroredInRtl().rotate(180f),
            )
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalIconButton(
            shapes = IconButtonDefaults.shapes(),
            onClick = actions::goForward,
            enabled = state.canGoForward,
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_study_chevron),
                contentDescription = stringResource(Res.string.study_forward),
                tint = if (state.canGoForward) colors.tint else colors.tertiaryText,
                modifier = Modifier.mirroredInRtl(),
            )
        }
        Spacer(Modifier.weight(1f))
        FilledIconButton(shapes = IconButtonDefaults.shapes(), onClick = onClose) {
            Icon(
                painter = painterResource(Res.drawable.ic_study_close),
                contentDescription = stringResource(Res.string.study_close),
            )
        }
    }
}

private val StudySegment.title: StringResource
    get() =
        when (this) {
            StudySegment.WORD -> Res.string.study_segment_word
            StudySegment.AYAH -> Res.string.study_segment_ayah
            StudySegment.PAGE -> Res.string.study_segment_page
            StudySegment.SURAH -> Res.string.study_segment_surah
        }

/**
 * Most of the screen: tall enough for long texts, short enough to show it is a sheet over the page. The ayah's
 * actions and share page take the same height when the panel opens them, so the sheet does not jump.
 */
internal const val PANEL_HEIGHT_FRACTION = 0.9f
