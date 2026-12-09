package io.github.haithamassoli44.quran.ui.study.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.haithamassoli44.quran.ui.designsystem.components.GroupedCard
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.ic_study_play
import io.github.haithamassoli44.quran.ui.resources.ic_study_stop
import io.github.haithamassoli44.quran.ui.resources.study_audio_failed
import io.github.haithamassoli44.quran.ui.resources.study_play_word
import io.github.haithamassoli44.quran.ui.resources.study_qiraat_note
import io.github.haithamassoli44.quran.ui.resources.study_stop_word
import io.github.haithamassoli44.quran.ui.resources.study_tab_irab
import io.github.haithamassoli44.quran.ui.resources.study_tab_meaning
import io.github.haithamassoli44.quran.ui.resources.study_tab_qiraat
import io.github.haithamassoli44.quran.ui.resources.study_tab_rasm
import io.github.haithamassoli44.quran.ui.resources.study_tab_sarf
import io.github.haithamassoli44.quran.ui.resources.study_tab_stats
import io.github.haithamassoli44.quran.ui.study.StudyTextBlock
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WordSegment(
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

internal val WordTab.title: StringResource
    get() =
        when (this) {
            WordTab.MEANING -> Res.string.study_tab_meaning
            WordTab.QIRAAT -> Res.string.study_tab_qiraat
            WordTab.SARF -> Res.string.study_tab_sarf
            WordTab.IRAB -> Res.string.study_tab_irab
            WordTab.RASM -> Res.string.study_tab_rasm
            WordTab.STATS -> Res.string.study_tab_stats
        }
