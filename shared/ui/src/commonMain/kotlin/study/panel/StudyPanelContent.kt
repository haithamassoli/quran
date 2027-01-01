package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.study_back
import com.haithamassoli.aywabayan.ui.resources.study_forward
import com.haithamassoli.aywabayan.ui.resources.study_page_caption
import com.haithamassoli.aywabayan.ui.resources.study_segment_ayah
import com.haithamassoli.aywabayan.ui.resources.study_segment_page
import com.haithamassoli.aywabayan.ui.resources.study_segment_surah
import com.haithamassoli.aywabayan.ui.resources.study_segment_word
import com.haithamassoli.aywabayan.ui.resources.study_surah_caption
import com.haithamassoli.aywabayan.ui.resources.study_tab_benefits
import com.haithamassoli.aywabayan.ui.resources.study_unavailable
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import com.haithamassoli.aywabayan.ui.study.SheetHeaderTitle
import com.haithamassoli.aywabayan.ui.study.StudyPanelSheet
import com.haithamassoli.aywabayan.ui.study.StudyTabRow
import com.haithamassoli.aywabayan.ui.study.StudyTextBlock
import com.haithamassoli.aywabayan.ui.study.SwipePager
import com.haithamassoli.aywabayan.ui.study.rememberSwipePlaces
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What the study panel's controls do; implemented by [StudyPanelViewModel]. */
internal interface StudyPanelActions {
    /** Opens the segment of [place] on its tab, or on the one it was left on when [place] names none. */
    fun show(place: StudyPlace)

    /** A swipe came to [place]. In a segment that is still loading it opens the tab at the end it came in by. */
    fun arrive(place: StudyPlace)

    fun selectTafsirBook(book: Int)

    fun selectIrabSource(source: IrabSource)

    fun selectAyahCountBook(book: AyahCountBook)

    fun togglePlayback()

    fun goBack()

    fun goForward()
}

/**
 * The body of [StudyPanelSheet], the Surah app's study panel in the Ayah design system: the header of every study
 * sheet, naming what is studied, a segmented control (الكلمة، الآية، الصفحة، علوم السورة), the segment's tabs, the
 * scrolling text of the selected tab, which a swipe changes too ([SwipePager]), and a toolbar that steps to the
 * previous or next word, ayah, page or surah. In الكلمة and الآية the header has the ayah's buttons
 * ([PanelAyahButtons]); the page and the surah have no single ayah to act on.
 *
 * The panel keeps a fixed height, so switching tabs does not resize the sheet.
 */
@Composable
internal fun StudyPanelContent(
    state: StudyPanelUiState,
    playback: PlaybackState,
    actions: StudyPanelActions,
    ayahActions: PanelAyahActions,
) {
    val places = rememberSwipePlaces(state.placeIn(state.segment), state.places(), onSwipe = actions::arrive)
    val open = { place: StudyPlace ->
        places.jumpTo(place)
        actions.show(place)
    }
    Column(Modifier.fillMaxWidth().fillMaxHeight(PANEL_HEIGHT_FRACTION)) {
        val aboutTheAyah = state.segment == StudySegment.WORD || state.segment == StudySegment.AYAH
        SheetHeader(
            title = { SheetHeaderTitle(caption(state), 20.sp) },
            actions = { if (aboutTheAyah) PanelAyahButtons(ayahActions) },
        )
        ConnectedChoices(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
            labels = StudySegment.entries.map { stringResource(it.title) },
            selectedIndex = state.segment.ordinal,
            onSelect = { open(state.placeIn(StudySegment.entries[it])) },
        )
        Box(Modifier.fadesInOn(state.segment)) { SegmentTabs(state, onSelect = open) }
        val arriving = Modifier.weight(1f).fadesInOn(places.jumps to state.steps)
        SwipePager(places, key = StudyPlace::key, modifier = arriving) { place ->
            // Until the next step: the pager would keep the lines past it too, and open an ayah the reader comes back to
            // half-way down.
            key(state.steps) {
                when (place.segment) {
                    StudySegment.WORD -> WordSegment(state.word, place.tab as? WordTab, playback, actions)
                    StudySegment.AYAH -> AyahSegment(state.ayah, place.tab as? AyahTab, actions)
                    StudySegment.PAGE -> PageSegment(state.page)
                    StudySegment.SURAH -> SurahSegment(state.surah, place.tab as? SurahTab, actions)
                }
            }
        }
        PanelToolbar(state, actions)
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

/** The row of the open segment's tabs; nothing until it has loaded, or when none of its tabs has content. */
@Composable
private fun SegmentTabs(
    state: StudyPanelUiState,
    onSelect: (StudyPlace) -> Unit,
) {
    val segment = state.segment
    if (segment == StudySegment.PAGE) {
        // One tab: its benefits. Translations are left out for now.
        if (state.page is Loadable.Ready) {
            StudyTabRow(listOf(stringResource(Res.string.study_tab_benefits)), selectedIndex = 0, onSelect = {})
        }
        return
    }
    val tabs = state.tabsIn(segment)
    if (tabs.isEmpty()) return
    StudyTabRow(
        titles = tabs.map { stringResource(it.label) },
        selectedIndex = tabs.indexOf(state.placeIn(segment).tab),
        onSelect = { onSelect(StudyPlace(segment, tabs[it])) },
    )
}

private val StudyTab.label: StringResource
    get() =
        when (this) {
            is WordTab -> title
            is AyahTab -> title
            is SurahTab -> title
        }

/** A segment's texts one under the other, all laid out at once: for all but the long ones ([LongTextBody]). */
@Composable
internal fun ScrollingBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/**
 * The [body] of a place in a segment. [loadable] decides between a spinner, a message, and the body, which scrolls by
 * itself.
 *
 * @param item what the body is about: the word, or the ayah and the book chosen for it. With another one the text fades
 *   in and starts at its top, as a long tafsir must not open the next one half-way down.
 */
@Composable
internal fun <T> SegmentBody(
    loadable: Loadable<T>,
    item: (T) -> Any,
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
            val shown = item(value)
            Box(Modifier.fadesInOn(shown).fillMaxWidth()) { key(shown) { body(value) } }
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
 * Previous and next for the open segment: the chevrons follow the reading direction, so "next" points left in
 * Arabic.
 */
@Composable
private fun PanelToolbar(
    state: StudyPanelUiState,
    actions: StudyPanelActions,
) {
    val notices = LocalNotices.current
    DisposableEffect(notices) {
        notices?.raisedInSheet = ToolbarHeight
        onDispose { notices?.raisedInSheet = 0.dp }
    }
    CardDivider()
    Row(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(Res.string.study_back, state.canGoBack, actions::goBack, turned = 180f)
        Spacer(Modifier.width(8.dp))
        StepButton(Res.string.study_forward, state.canGoForward, actions::goForward)
    }
}

/** A step button and the room around it: a message in the panel keeps clear of them. */
private val ToolbarHeight = 56.dp

/** @param turned how far, in degrees, the chevron is turned from pointing forward. */
@Composable
private fun StepButton(
    label: StringResource,
    enabled: Boolean,
    onClick: () -> Unit,
    turned: Float = 0f,
) {
    val colors = AyWaBayanThemeTokens.colors
    FilledTonalIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), enabled = enabled) {
        Icon(
            painter = painterResource(Res.drawable.ic_study_chevron),
            contentDescription = stringResource(label),
            tint = if (enabled) colors.tint else colors.tertiaryText,
            modifier = Modifier.mirroredInRtl().rotate(turned),
        )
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
