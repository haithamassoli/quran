package io.github.haithamassoli44.quran.ui.study.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.data.pack.PackFont
import io.github.haithamassoli44.quran.ui.designsystem.components.CardDivider
import io.github.haithamassoli44.quran.ui.designsystem.components.GroupedCard
import io.github.haithamassoli44.quran.ui.designsystem.components.isArabicUi
import io.github.haithamassoli44.quran.ui.designsystem.components.localizedNumber
import io.github.haithamassoli44.quran.ui.designsystem.components.mirroredInRtl
import io.github.haithamassoli44.quran.ui.designsystem.components.reference
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.ic_study_chevron
import io.github.haithamassoli44.quran.ui.resources.ic_study_close
import io.github.haithamassoli44.quran.ui.resources.ic_study_play
import io.github.haithamassoli44.quran.ui.resources.ic_study_stop
import io.github.haithamassoli44.quran.ui.resources.study_audio_failed
import io.github.haithamassoli44.quran.ui.resources.study_back
import io.github.haithamassoli44.quran.ui.resources.study_close
import io.github.haithamassoli44.quran.ui.resources.study_forward
import io.github.haithamassoli44.quran.ui.resources.study_page_caption
import io.github.haithamassoli44.quran.ui.resources.study_play_word
import io.github.haithamassoli44.quran.ui.resources.study_qiraat_note
import io.github.haithamassoli44.quran.ui.resources.study_segment_ayah
import io.github.haithamassoli44.quran.ui.resources.study_segment_page
import io.github.haithamassoli44.quran.ui.resources.study_segment_surah
import io.github.haithamassoli44.quran.ui.resources.study_segment_word
import io.github.haithamassoli44.quran.ui.resources.study_stop_word
import io.github.haithamassoli44.quran.ui.resources.study_surah_caption
import io.github.haithamassoli44.quran.ui.resources.study_unavailable
import io.github.haithamassoli44.quran.ui.study.StudyBodyFontSize
import io.github.haithamassoli44.quran.ui.study.StudyBodyLineHeight
import io.github.haithamassoli44.quran.ui.study.StudySegmentedControl
import io.github.haithamassoli44.quran.ui.study.StudyTabRow
import io.github.haithamassoli44.quran.ui.study.StudyTextBlock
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
 * the selected tab, and a toolbar that steps to the previous or next word, ayah, page or surah.
 *
 * The panel keeps a fixed height, so switching tabs does not resize the sheet.
 */
@Composable
internal fun ColumnScope.StudyPanelContent(
    state: StudyPanelUiState,
    playback: PlaybackState,
    actions: StudyPanelActions,
    onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().fillMaxHeight(PANEL_HEIGHT_FRACTION)) {
        Spacer(Modifier.height(16.dp))
        StudySegmentedControl(
            labels = StudySegment.entries.map { stringResource(it.title) },
            selectedIndex = state.segment.ordinal,
            onSelect = { actions.selectSegment(StudySegment.entries[it]) },
        )
        Text(
            text = caption(state),
            fontSize = 14.sp,
            color = QuranThemeTokens.colors.tint,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp, start = 16.dp, end = 16.dp),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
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
    val arabic = isArabicUi()
    val ayah = state.focus.ayah
    return when (state.segment) {
        StudySegment.WORD, StudySegment.AYAH -> {
            ayah.reference(arabic)
        }

        StudySegment.PAGE -> {
            stringResource(Res.string.study_page_caption, localizedNumber(state.focus.page))
        }

        StudySegment.SURAH -> {
            val name = if (arabic) ayah.surahInfo.nameArabic else ayah.surahInfo.nameTransliterated
            stringResource(Res.string.study_surah_caption, name)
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
    when (loadable) {
        Loadable.Loading -> {
            Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
                CircularProgressIndicator(color = QuranThemeTokens.colors.tint)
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
                key(value) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        content(value)
                    }
                }
            }
        }
    }
}

@Composable
private fun WordSegment(
    word: Loadable<WordPart>,
    playback: PlaybackState,
    actions: StudyPanelActions,
) {
    SegmentBody(
        loadable = word,
        tabs = { part -> part.tabs.map { stringResource(it.title) } },
        selectedTab = { part -> part.tabs.indexOf(part.selected) },
        onSelectTab = { part, index -> actions.selectWordTab(part.tabs[index]) },
    ) { part ->
        WordInAyah(part)
        WordTitle(part.study, playback, actions::togglePlayback)
        part.selected?.let { tab -> GroupedCard { WordTabBody(part.study, tab) } }
    }
}

/** The ayah in grey with the studied word in the reference colour, as the Surah app opens its word tabs. */
@Composable
private fun WordInAyah(part: WordPart) {
    val colors = QuranThemeTokens.colors
    val text =
        remember(part.ayahWords, part.study.ref, colors) {
            buildAnnotatedString {
                part.ayahWords.forEachIndexed { index, word ->
                    if (index > 0) append(' ')
                    val style =
                        if (word.ref == part.study.ref) {
                            SpanStyle(color = colors.tafsirReference)
                        } else {
                            SpanStyle(color = colors.secondaryText)
                        }
                    withStyle(style) { append(word.displayText) }
                }
            }
        }
    Text(
        text = text,
        fontFamily = rememberPackFont(PackFont.HAFS),
        fontSize = 22.sp,
        lineHeight = 44.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

/** The word large in tint, with the play button of its recitation beside it. */
@Composable
private fun WordTitle(
    study: WordStudy,
    playback: PlaybackState,
    onTogglePlayback: () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = study.displayText,
                fontFamily = rememberPackFont(PackFont.HAFS),
                fontSize = 44.sp,
                lineHeight = 80.sp,
                color = colors.tint,
            )
            PlayButton(playback, onTogglePlayback)
        }
        if (playback == PlaybackState.FAILED) {
            Text(text = stringResource(Res.string.study_audio_failed), fontSize = 13.sp, color = colors.redText)
        }
    }
}

/** The word as shown in the panel: its uthmani spelling when the pack has one. */
internal val WordStudy.displayText: String get() = textUthmani ?: text

/** A 48 dp tint circle: play, a spinner while the clip buffers, or stop while it plays. */
@Composable
private fun PlayButton(
    playback: PlaybackState,
    onClick: () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    val playing = playback == PlaybackState.LOADING || playback == PlaybackState.PLAYING
    val label = stringResource(if (playing) Res.string.study_stop_word else Res.string.study_play_word)
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.tintHighlight)
                .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when (playback) {
            PlaybackState.LOADING -> {
                CircularProgressIndicator(color = colors.tint, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
            }

            PlaybackState.PLAYING -> {
                Icon(painterResource(Res.drawable.ic_study_stop), contentDescription = label, tint = colors.tint)
            }

            PlaybackState.IDLE, PlaybackState.FAILED -> {
                Icon(painterResource(Res.drawable.ic_study_play), contentDescription = label, tint = colors.tint)
            }
        }
    }
}

@Composable
private fun WordTabBody(
    study: WordStudy,
    tab: WordTab,
) {
    when (tab) {
        WordTab.STATS -> {
            WordStatistics(study)
        }

        WordTab.QIRAAT -> {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                study.textOf(WordTab.QIRAAT)?.let { QiraatView(parseQiraat(it)) }
                study.presentQiraatNote?.let { note ->
                    Text(
                        text = stringResource(Res.string.study_qiraat_note),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = QuranThemeTokens.colors.secondaryText,
                    )
                    StudyTextBlock(note)
                }
            }
        }

        else -> {
            study.textOf(tab)?.let { StudyTextBlock(it, Modifier.padding(16.dp)) }
        }
    }
}

/** القراءات of one word: each section under its title, each reader in tint before the reading. */
@Composable
internal fun QiraatView(sections: List<QiraatSection>) {
    val colors = QuranThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sections.forEach { section ->
            section.title?.let {
                Text(text = it, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.tafsirReference)
            }
            section.entries.forEach { entry ->
                val text =
                    buildAnnotatedString {
                        entry.reader?.let { reader ->
                            withStyle(SpanStyle(color = colors.tint, fontWeight = FontWeight.SemiBold)) {
                                append(reader)
                            }
                            append(": ")
                        }
                        append(entry.reading)
                    }
                Text(text = text, fontSize = StudyBodyFontSize, lineHeight = StudyBodyLineHeight, color = colors.text)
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
        color = QuranThemeTokens.colors.secondaryText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    )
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
    val colors = QuranThemeTokens.colors
    CardDivider()
    Row(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions::goBack, enabled = state.canGoBack) {
            Icon(
                painter = painterResource(Res.drawable.ic_study_chevron),
                contentDescription = stringResource(Res.string.study_back),
                tint = if (state.canGoBack) colors.tint else colors.tertiaryText,
                modifier = Modifier.mirroredInRtl().rotate(180f),
            )
        }
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = actions::goForward, enabled = state.canGoForward) {
            Icon(
                painter = painterResource(Res.drawable.ic_study_chevron),
                contentDescription = stringResource(Res.string.study_forward),
                tint = if (state.canGoForward) colors.tint else colors.tertiaryText,
                modifier = Modifier.mirroredInRtl(),
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(Res.drawable.ic_study_close),
                contentDescription = stringResource(Res.string.study_close),
                tint = colors.tint,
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

/** Most of the screen: tall enough for long texts, short enough to show it is a sheet over the page. */
private const val PANEL_HEIGHT_FRACTION = 0.9f
