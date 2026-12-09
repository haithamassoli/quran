package io.github.haithamassoli44.quran.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.data.pack.PackFont
import io.github.haithamassoli44.quran.ui.components.localizedNumber
import io.github.haithamassoli44.quran.ui.components.mirroredInRtl
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.ic_study_chevron
import io.github.haithamassoli44.quran.ui.resources.ic_study_library
import io.github.haithamassoli44.quran.ui.resources.ic_study_play
import io.github.haithamassoli44.quran.ui.resources.ic_study_stop
import io.github.haithamassoli44.quran.ui.resources.study_audio_failed
import io.github.haithamassoli44.quran.ui.resources.study_ayah_tafsir
import io.github.haithamassoli44.quran.ui.resources.study_play_word
import io.github.haithamassoli44.quran.ui.resources.study_qiraat_note
import io.github.haithamassoli44.quran.ui.resources.study_root
import io.github.haithamassoli44.quran.ui.resources.study_stats_root
import io.github.haithamassoli44.quran.ui.resources.study_stats_word
import io.github.haithamassoli44.quran.ui.resources.study_stop_word
import io.github.haithamassoli44.quran.ui.resources.study_tab_irab
import io.github.haithamassoli44.quran.ui.resources.study_tab_meaning
import io.github.haithamassoli44.quran.ui.resources.study_tab_qiraat
import io.github.haithamassoli44.quran.ui.resources.study_tab_rasm
import io.github.haithamassoli44.quran.ui.resources.study_tab_sarf
import io.github.haithamassoli44.quran.ui.resources.study_tab_stats
import io.github.haithamassoli44.quran.ui.resources.study_word_no_tabs
import io.github.haithamassoli44.quran.ui.resources.study_word_unavailable
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The body of [WordStudySheet]: the Surah app's word panel in the Ayah design system. A header with the word,
 * its root, translation and a play button; a row of tabs; the scrolling text of the selected tab; and a footer
 * that opens the ayah's tafsir.
 */
@Composable
internal fun ColumnScope.WordStudyContent(
    state: WordStudyUiState,
    playback: PlaybackState,
    onTogglePlayback: () -> Unit,
    onSelectTab: (WordTab) -> Unit,
    onOpenTafsir: () -> Unit,
    footerSubtitle: String,
) {
    when (state) {
        WordStudyUiState.Loading -> {
            Box(Modifier.fillMaxWidth().height(LoadingHeight), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = QuranThemeTokens.colors.tint)
            }
        }

        WordStudyUiState.Unavailable -> {
            MessageText(stringResource(Res.string.study_word_unavailable))
        }

        is WordStudyUiState.Loaded -> {
            WordHeader(state.study, playback, onTogglePlayback)
            if (state.tabs.isEmpty()) {
                MessageText(stringResource(Res.string.study_word_no_tabs))
            } else {
                WordTabs(state.tabs, state.selectedTab, onSelectTab)
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                ) {
                    state.selectedTab?.let { WordTabBody(state.study, it) }
                }
            }
        }
    }
    GroupedCard(modifier = Modifier.padding(vertical = 16.dp).navigationBarsPadding()) {
        CardRow(
            icon = painterResource(Res.drawable.ic_study_library),
            title = stringResource(Res.string.study_ayah_tafsir),
            subtitle = footerSubtitle,
            onClick = onOpenTafsir,
            trailing = {
                Icon(
                    painter = painterResource(Res.drawable.ic_study_chevron),
                    contentDescription = null,
                    tint = QuranThemeTokens.colors.groupedAccessory,
                    modifier = Modifier.mirroredInRtl(),
                )
            },
        )
    }
}

@Composable
private fun WordHeader(
    study: WordStudy,
    playback: PlaybackState,
    onTogglePlayback: () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    Column(Modifier.fillMaxWidth().background(colors.secondaryGroupedBackground).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = study.textUthmani ?: study.text,
                    fontFamily = rememberPackFont(PackFont.HAFS),
                    fontSize = 40.sp,
                    lineHeight = 72.sp,
                    color = colors.tint,
                )
                study.presentRoot?.let {
                    Text(
                        text = stringResource(Res.string.study_root, it),
                        fontSize = 15.sp,
                        color = colors.secondaryText,
                    )
                }
                study.translationEnglish.present()?.let {
                    Text(
                        text = it,
                        fontSize = 15.sp,
                        color = colors.text,
                        style = TextStyle(textDirection = TextDirection.Ltr),
                    )
                }
            }
            PlayButton(playback, onTogglePlayback)
        }
        if (playback == PlaybackState.FAILED) {
            Text(
                text = stringResource(Res.string.study_audio_failed),
                fontSize = 13.sp,
                color = colors.redText,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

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

/**
 * Horizontally scrolling tabs drawn like Ayah's segmented control: 4 dp corners, a 1 dp stroke, and the selected
 * tab in tint on a light tint fill.
 */
@Composable
private fun WordTabs(
    tabs: List<WordTab>,
    selected: WordTab?,
    onSelect: (WordTab) -> Unit,
) {
    val colors = QuranThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == selected
            Box(
                modifier =
                    Modifier
                        .heightIn(min = 36.dp)
                        .clip(TabShape)
                        .background(if (isSelected) colors.tintHighlight else colors.secondaryGroupedBackground)
                        .border(1.dp, if (isSelected) colors.tint else colors.pillBorder, TabShape)
                        .clickable(role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(tab.title),
                    fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) colors.tint else colors.secondaryText,
                )
            }
        }
    }
}

@Composable
private fun WordTabBody(
    study: WordStudy,
    tab: WordTab,
) {
    GroupedCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                WordTab.STATS -> {
                    WordStats(study)
                }

                WordTab.QIRAAT -> {
                    study.textOf(WordTab.QIRAAT)?.let { BodyText(it) }
                    study.presentQiraatNote?.let { note ->
                        Text(
                            text = stringResource(Res.string.study_qiraat_note),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = QuranThemeTokens.colors.secondaryText,
                        )
                        BodyText(note)
                    }
                }

                else -> {
                    study.textOf(tab)?.let { BodyText(it) }
                }
            }
        }
    }
}

@Composable
private fun WordStats(study: WordStudy) {
    study.wordFrequency?.let { StatRow(stringResource(Res.string.study_stats_word), localizedNumber(it)) }
    study.rootFrequency?.let { StatRow(stringResource(Res.string.study_stats_root), localizedNumber(it)) }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
) {
    val colors = QuranThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, fontSize = 16.sp, color = colors.text, modifier = Modifier.weight(1f))
        Spacer(Modifier.size(16.dp))
        Text(text = value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = colors.tint)
    }
}

@Composable
private fun BodyText(raw: String) {
    Text(
        text = rememberStudyText(raw),
        fontSize = StudyBodyFontSize,
        lineHeight = StudyBodyLineHeight,
        color = QuranThemeTokens.colors.text,
    )
}

@Composable
private fun MessageText(text: String) {
    Text(
        text = text,
        fontSize = 16.sp,
        color = QuranThemeTokens.colors.secondaryText,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    )
}

private val WordTab.title: StringResource
    get() =
        when (this) {
            WordTab.MEANING -> Res.string.study_tab_meaning
            WordTab.IRAB -> Res.string.study_tab_irab
            WordTab.SARF -> Res.string.study_tab_sarf
            WordTab.RASM -> Res.string.study_tab_rasm
            WordTab.QIRAAT -> Res.string.study_tab_qiraat
            WordTab.STATS -> Res.string.study_tab_stats
        }

private val TabShape = RoundedCornerShape(4.dp)
private val LoadingHeight = 160.dp
