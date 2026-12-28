package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.components.sheetBodyPadding
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.downloads.TajweedActions
import com.haithamassoli.aywabayan.ui.downloads.TajweedDownload
import com.haithamassoli.aywabayan.ui.downloads.TajweedRow
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_palette
import com.haithamassoli.aywabayan.ui.resources.tajweed_focused
import com.haithamassoli.aywabayan.ui.resources.tajweed_key
import com.haithamassoli.aywabayan.ui.resources.tajweed_on_page
import com.haithamassoli.aywabayan.ui.resources.tajweed_on_pages
import com.haithamassoli.aywabayan.ui.resources.tajweed_source
import com.haithamassoli.aywabayan.ui.resources.tajweed_words_few
import com.haithamassoli.aywabayan.ui.resources.tajweed_words_many
import com.haithamassoli.aywabayan.ui.resources.tajweed_words_none
import com.haithamassoli.aywabayan.ui.resources.tajweed_words_one
import com.haithamassoli.aywabayan.ui.resources.tajweed_words_two
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import com.haithamassoli.aywabayan.ui.study.StudySheet
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The palette beside the mode, which opens the key of the colours ([TajweedKeySheet]). While the page colours one rule
 * alone, a dot in its colour stands on the palette: most pages have no «مدّ لازم», and a page all in ink would otherwise
 * look like a failure.
 */
@Composable
internal fun TajweedKeyButton(
    onClick: () -> Unit,
    viewModel: ReaderViewModel = koinViewModel(),
) {
    val focus by viewModel.tajweedFocus.collectAsStateWithLifecycle()
    val colors = AyWaBayanThemeTokens.colors
    val motion = MaterialTheme.motionScheme
    val state = if (focus == TajweedFocus.ALL) null else stringResource(Res.string.tajweed_focused, focus.name())
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.semantics { if (state != null) stateDescription = state },
    ) {
        Box {
            Icon(painterResource(Res.drawable.ic_palette), stringResource(Res.string.tajweed_key), tint = colors.tint)
            AnimatedContent(
                focus,
                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp),
                transitionSpec = {
                    (scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec())) togetherWith
                        (scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()))
                },
            ) { shown ->
                // The ring in the colour of the bar parts the dot from the palette under it.
                if (shown != TajweedFocus.ALL) {
                    FocusDot(shown, Modifier.background(colors.quranBars, CircleShape).padding(2.dp).size(10.dp))
                }
            }
        }
    }
}

/** The colours of [focus]: a dot, cut into one slice for each of its rules. */
@Composable
private fun FocusDot(
    focus: TajweedFocus,
    modifier: Modifier = Modifier,
) {
    val night = AyWaBayanThemeTokens.colors.isDark
    Canvas(modifier) {
        val sweep = FULL_TURN / focus.rules.size
        focus.rules.forEachIndexed { index, rule ->
            drawArc(rule.color(night), startAngle = index * sweep - FULL_TURN / 4, sweepAngle = sweep, useCenter = true)
        }
    }
}

/**
 * «مفتاح ألوان التجويد»: what each colour marks, and the choice of the one the page keeps. A row chosen applies and
 * closes the sheet, as a mode does ([DisplaySheet]), so that the page shows it at once. The madds stand on the right and
 * the other rules on the left on a phone on its side, one above the other elsewhere ([SheetColumns]).
 *
 * @param pages the page on screen, or the two facing ones, whose words the rows count.
 */
@Composable
private fun TajweedKeySheet(
    pages: IntRange,
    place: SheetPlace,
    onDismiss: () -> Unit,
    viewModel: ReaderViewModel = koinViewModel(),
) {
    val focus by viewModel.tajweedFocus.collectAsStateWithLifecycle()
    val index = koinInject<TajweedIndex>()
    val logger = koinInject<Logger>()
    val words by produceState<Map<TajweedFocus, Int>?>(null, pages) {
        value = logger.loadOrNull("the words of each tajweed rule") { index.words(pages) }
    }
    val choose: (TajweedFocus) -> Unit = { choice ->
        onDismiss()
        viewModel.setTajweedFocus(choice)
    }
    StudySheet(onDismiss, place = place) {
        SheetHeader(
            title = {
                Text(
                    stringResource(Res.string.tajweed_key),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            },
        )
        SheetColumns(
            gap = GroupGap,
            columnGap = 16.dp,
            modifier = Modifier.padding(horizontal = 16.dp).selectableGroup(),
            columnPadding = sheetBodyPadding(),
            first = {
                FocusRows(listOf(TajweedFocus.ALL), focus, words, choose)
                FocusRows(Madds, focus, words, choose)
            },
            second = {
                FocusRows(OtherRules, focus, words, choose)
                CountedPages(pages)
                val download = koinInject<TajweedDownload>()
                val status by download.status.collectAsStateWithLifecycle()
                TajweedRow(status, TajweedActions(download::download, download::cancel))
                Text(
                    stringResource(Res.string.tajweed_source),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                )
            },
        )
    }
}

/** The key over [position]'s page while [panels] has it open. */
@Composable
internal fun TajweedKeyPanel(
    panels: ReaderPanels,
    position: ReaderPosition,
) {
    if (!panels.tajweedKey) return
    TajweedKeySheet(
        position.pages,
        readerSheetPlace(position, practicing = false),
        onDismiss = { panels.tajweedKey = false },
    )
}

@Composable
private fun CountedPages(pages: IntRange) {
    val first = pages.first.toArabicIndicDigits()
    Text(
        if (pages.first == pages.last) {
            stringResource(Res.string.tajweed_on_page, first)
        } else {
            stringResource(Res.string.tajweed_on_pages, first, pages.last.toArabicIndicDigits())
        },
        Modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = AyWaBayanThemeTokens.colors.secondaryText,
    )
}

/** Choices that go together, as the rows of one group. */
@Composable
private fun FocusRows(
    choices: List<TajweedFocus>,
    selected: TajweedFocus,
    words: Map<TajweedFocus, Int>?,
    choose: (TajweedFocus) -> Unit,
) {
    // On a phone on its side the last madds start under the edge of the sheet.
    val chosen = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { if (selected in choices) chosen.bringIntoView() }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        choices.forEachIndexed { index, focus ->
            SegmentedListItem(
                selected = focus == selected,
                onClick = { choose(focus) },
                modifier = if (focus == selected) Modifier.bringIntoViewRequester(chosen) else Modifier,
                shapes = ListItemDefaults.segmentedShapes(index, choices.size),
                colors = settingsItemColors(),
                leadingContent = { FocusDot(focus, Modifier.size(20.dp)) },
                supportingContent = focus.detail?.let { detail -> { Text(stringResource(detail)) } },
                verticalAlignment = Alignment.CenterVertically,
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        words?.get(focus)?.let { count ->
                            Text(
                                countString(count, WordCount, count.toArabicIndicDigits()),
                                style = MaterialTheme.typography.labelMedium,
                                color = AyWaBayanThemeTokens.colors.secondaryText,
                            )
                        }
                        MenuCheck(focus == selected)
                    }
                },
            ) {
                Text(focus.name())
            }
        }
    }
}

private val Madds =
    listOf(
        TajweedFocus.MADDS,
        TajweedFocus.NORMAL,
        TajweedFocus.PERMITTED,
        TajweedFocus.CONNECTED,
        TajweedFocus.NECESSARY,
    )

private val OtherRules =
    listOf(TajweedFocus.GHUNNAH, TajweedFocus.QALQALAH, TajweedFocus.HEAVY, TajweedFocus.SILENT)

private val WordCount =
    CountForms(
        none = Res.string.tajweed_words_none,
        one = Res.string.tajweed_words_one,
        two = Res.string.tajweed_words_two,
        few = Res.string.tajweed_words_few,
        many = Res.string.tajweed_words_many,
    )

/** Between the groups of rows. */
private val GroupGap = 12.dp

private const val FULL_TURN = 360f
