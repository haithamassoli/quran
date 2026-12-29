package com.haithamassoli.aywabayan.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.designsystem.components.largeText
import com.haithamassoli.aywabayan.ui.designsystem.components.localizedLabel
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_library
import com.haithamassoli.aywabayan.ui.resources.study_segment_surah
import com.haithamassoli.aywabayan.ui.resources.study_stats_ayahs
import com.haithamassoli.aywabayan.ui.resources.study_stats_order
import com.haithamassoli.aywabayan.ui.resources.study_surah_caption
import com.haithamassoli.aywabayan.ui.resources.surah_info_goal
import com.haithamassoli.aywabayan.ui.resources.surah_info_listen
import com.haithamassoli.aywabayan.ui.resources.surah_info_revelation
import com.haithamassoli.aywabayan.ui.resources.surah_info_study_summary
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The card of a surah («بطاقة السورة»), which a press on its name opens: what a reader asks as a surah begins, read at
 * a glance, and the ways on from there. Everything longer (its names, the story of its revelation, its virtues) is the
 * study panel's, one tap away: texts with footnotes do not summarise themselves.
 *
 * @param onStudy opens «علوم السورة» of the study panel, given the page the surah starts on.
 * @param onListen recites the surah from its start; `null` while memorizing, whose page must not turn with a
 *   recitation.
 */
@Composable
internal fun SurahInfoSheet(
    surah: Int,
    onDismiss: () -> Unit,
    onStudy: (startPage: Int) -> Unit,
    onListen: (() -> Unit)?,
    place: SheetPlace = SheetPlace(),
) {
    val viewModel =
        koinViewModel<SurahInfoViewModel>(viewModelStoreOwner = rememberSheetViewModelStoreOwner(surah)) {
            parametersOf(surah)
        }
    val read by viewModel.state.collectAsStateWithLifecycle()
    // A few rows of the pack: the sheet waits for them rather than grow under the reader's eyes as it slides in.
    val state = read ?: return
    ModalSheet(
        onDismiss = onDismiss,
        modifier = place.modifier,
        maxWidth = place.maxWidth,
        scrimColor = place.scrim ?: BottomSheetDefaults.ScrimColor,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
    ) {
        SheetColumns(
            gap = 12.dp,
            // The cards keep their own margins from the sides.
            columnGap = 0.dp,
            columnPadding = PaddingValues(bottom = 16.dp),
            first = {
                SurahName(surah, state.titleCodePoint)
                SurahFacts(surah, state.revelationOrder)
            },
        ) {
            state.goal?.let { SurahGoal(it) }
            GroupedCard {
                CardRow(
                    icon = painterResource(Res.drawable.ic_study_library),
                    title = stringResource(Res.string.study_segment_surah),
                    subtitle = stringResource(Res.string.surah_info_study_summary),
                    onClick = { onStudy(state.startPage ?: 1) },
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_study_chevron),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp).mirroredInRtl(),
                        tint = AyWaBayanThemeTokens.colors.secondaryText,
                    )
                }
            }
            if (onListen != null) ListenButton(onListen)
        }
    }
}

/** The name as the banner of the page spells it; in the letters of the app where the pack has no glyph for it. */
@Composable
private fun SurahName(
    surah: Int,
    titleCodePoint: Int?,
) {
    val name = stringResource(Res.string.study_surah_caption, Surahs.get(surah)?.nameArabic.orEmpty())
    val titles = rememberPackFont(PackFont.QURAN_TITLES)
    // Large enough at any text size, and one line at every one: it does not grow with the system's.
    val size = with(LocalDensity.current) { TitleSize.toSp() }
    val glyph = titleCodePoint?.takeIf { titles != null }
    Text(
        text = glyph?.toChar()?.toString() ?: name,
        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = if (glyph == null) size / 2 else size),
        style = if (glyph == null) LocalTextStyle.current.asHeading() else LocalTextStyle.current,
        fontFamily = titles.takeIf { glyph != null } ?: LocalTextStyle.current.fontFamily,
        color = AyWaBayanThemeTokens.colors.text,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier =
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics {
                heading()
                contentDescription = name
            },
    )
}

private val TitleSize = 56.dp

private class Fact(
    val value: String,
    val label: String,
)

/** Side by side like a connected group of buttons: one thing in three parts. With large text, rows of a card. */
@Composable
private fun SurahFacts(
    surah: Int,
    revelationOrder: Int?,
) {
    val info = Surahs.get(surah) ?: return
    val facts =
        listOfNotNull(
            Fact(info.revelationPlace.localizedLabel(), stringResource(Res.string.surah_info_revelation)),
            Fact(info.ayahCount.toArabicIndicDigits(), stringResource(Res.string.study_stats_ayahs)),
            revelationOrder?.let { Fact(it.toArabicIndicDigits(), stringResource(Res.string.study_stats_order)) },
        )
    if (largeText) {
        GroupedCard {
            facts.forEachIndexed { index, fact ->
                if (index > 0) CardDivider()
                FactRow(fact)
            }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Max).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        facts.forEachIndexed { index, fact ->
            FactTile(fact, tileShape(index, facts.size), Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** The card's corners at the ends of the group, and small ones where two tiles meet. */
@Composable
private fun tileShape(
    index: Int,
    count: Int,
): Shape {
    val card = MaterialTheme.shapes.large
    val inner = CornerSize(6.dp)
    val first = index == 0
    val last = index == count - 1
    return card.copy(
        topStart = if (first) card.topStart else inner,
        bottomStart = if (first) card.bottomStart else inner,
        topEnd = if (last) card.topEnd else inner,
        bottomEnd = if (last) card.bottomEnd else inner,
    )
}

@Composable
private fun FactTile(
    fact: Fact,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Surface(modifier.semantics(mergeDescendants = true) {}, shape, color = colors.secondaryGroupedBackground) {
        Column(
            Modifier.padding(horizontal = 4.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(fact.value, color = colors.text, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1)
            Text(fact.label, color = colors.secondaryText, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
    }
}

@Composable
private fun FactRow(fact: Fact) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(fact.label, Modifier.weight(1f), colors.secondaryText, style = MaterialTheme.typography.bodyMedium)
        Text(fact.value, color = colors.text, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

/** The one sentence the surah is about, in the tint of what matters most here. */
@Composable
private fun SurahGoal(goal: String) {
    val colors = AyWaBayanThemeTokens.colors
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics(mergeDescendants = true) {},
        MaterialTheme.shapes.large,
        color = colors.tintHighlight,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(Res.string.surah_info_goal),
                color = colors.tint,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
            Text(goal, color = colors.text, fontSize = 18.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ListenButton(onListen: () -> Unit) {
    val height = ButtonDefaults.MediumContainerHeight
    Button(
        onClick = onListen,
        shapes = ButtonDefaults.shapesFor(height),
        contentPadding = ButtonDefaults.contentPaddingFor(height),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = height),
    ) {
        Icon(painterResource(Res.drawable.ic_headphones), null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
        Text(
            stringResource(Res.string.surah_info_listen),
            Modifier.padding(start = ButtonDefaults.iconSpacingFor(height)),
            style = ButtonDefaults.textStyleFor(height),
        )
    }
}
