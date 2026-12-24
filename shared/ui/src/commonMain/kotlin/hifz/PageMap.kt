package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzPage
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.HifzView
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.mushaf
import com.haithamassoli.aywabayan.core.hifz.state
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_cell_state
import com.haithamassoli.aywabayan.ui.resources.hifz_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_map
import com.haithamassoli.aywabayan.ui.resources.hifz_map_all
import com.haithamassoli.aywabayan.ui.resources.hifz_map_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_map_known
import com.haithamassoli.aywabayan.ui.resources.hifz_never
import com.haithamassoli.aywabayan.ui.resources.hifz_not_known
import com.haithamassoli.aywabayan.ui.resources.hifz_page
import com.haithamassoli.aywabayan.ui.resources.hifz_page_claim
import com.haithamassoli.aywabayan.ui.resources.hifz_page_last
import com.haithamassoli.aywabayan.ui.resources.hifz_page_open
import com.haithamassoli.aywabayan.ui.resources.hifz_page_remove
import com.haithamassoli.aywabayan.ui.resources.hifz_page_set
import com.haithamassoli.aywabayan.ui.resources.hifz_page_set_new
import com.haithamassoli.aywabayan.ui.resources.hifz_place
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * «خريطة الصفحات»: a line for each juz with a bar for each of its pages, and the pages themselves, large enough to
 * touch, once the juz is opened. The bars differ in height as well as in colour: firm ones are tall, forgotten ones
 * low.
 */
@Composable
internal fun ColumnScope.PageMap(
    view: HifzView,
    choose: (Int) -> Unit,
) {
    var all by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    val known = remember(view) { (1..MushafUnits.JUZS).filter { view.juzs[it - 1].known > 0 } }
    val shown = if (all) (1..MushafUnits.JUZS).toList() else known
    SectionTitle(Res.string.hifz_map)
    Quiet(stringResource(Res.string.hifz_map_hint))
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        shown.forEachIndexed { index, juz ->
            JuzRow(juz, view, juz == opened, joinedShape(index, shown.size), choose) {
                opened = juz.takeIf { it != opened }
            }
        }
    }
    if (known.size < MushafUnits.JUZS) {
        TextButton(onClick = { all = !all }) {
            Text(stringResource(if (all) Res.string.hifz_map_known else Res.string.hifz_map_all))
        }
    }
}

@Composable
private fun JuzRow(
    juz: Int,
    view: HifzView,
    open: Boolean,
    shape: Shape,
    choose: (Int) -> Unit,
    toggle: () -> Unit,
) {
    val pages = MushafUnits.pagesOfJuz(juz)
    val known = counted(view.juzs[juz - 1].known, PageForms)
    val name = stringResource(Res.string.hifz_juz, juz.toArabicIndicDigits())
    Surface(shape = shape, color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = toggle)
                    .semantics { stateDescription = known }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, Modifier.widthIn(min = 72.dp), style = MaterialTheme.typography.titleSmall)
                PageBars(pages.map { view.pages[it - 1] }, Modifier.weight(1f).height(24.dp))
            }
            Unfolding(open) {
                FlowRow(
                    Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (page in pages) PageCell(page, view.pages[page - 1]) { choose(page) }
                }
            }
        }
    }
}

/** One canvas for the twenty bars: thirty rows of twenty boxes each would be six hundred nodes. */
@Composable
private fun PageBars(
    codes: List<Int>,
    modifier: Modifier = Modifier,
) {
    val tones = HifzStrength.entries.associateWith { it.look().tone }
    val ground = AyWaBayanThemeTokens.colors.separator
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        val step = size.width / MOST_PAGES
        val width = step * BAR_SHARE
        codes.forEachIndexed { index, code ->
            val strength = HifzPage.strength(code)
            val height = size.height * strength.height()
            val left = if (mirrored) size.width - step * (index + 1) else step * index
            drawRoundRect(
                color = strength?.let { tones.getValue(it).copy(alpha = fading(HifzPage.age(code))) } ?: ground,
                topLeft = Offset(left, size.height - height),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
    }
}

@Suppress("MagicNumber") // Shares of the row's height, in the order of the strengths.
private fun HifzStrength?.height(): Float =
    when (this) {
        HifzStrength.STRONG -> 1f
        HifzStrength.FAIR -> 0.75f
        HifzStrength.WEAK -> 0.5f
        HifzStrength.LOST -> 0.3f
        HifzStrength.UNTESTED -> 0.6f
        null -> 0.15f
    }

@Composable
private fun PageCell(
    page: Int,
    code: Int,
    choose: () -> Unit,
) {
    val strength = HifzPage.strength(code)
    val look = strength.look()
    val state = stringResource(strength?.label ?: Res.string.hifz_not_known)
    val name = stringResource(Res.string.hifz_page, page.toArabicIndicDigits())
    Surface(
        onClick = choose,
        shape = RoundedCornerShape(14.dp),
        color = look.fill.copy(alpha = if (strength == null) 1f else fading(HifzPage.age(code))),
        contentColor = AyWaBayanThemeTokens.colors.text,
        border = if (strength == null) BorderStroke(1.dp, AyWaBayanThemeTokens.colors.separator) else null,
        modifier =
            Modifier.size(48.dp).semantics {
                contentDescription = name
                stateDescription = state
            },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                page.toArabicIndicDigits(),
                Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.labelLarge,
            )
            look.mark?.let { Icon(painterResource(it), null, Modifier.size(12.dp), tint = look.ink) }
        }
    }
}

/** What is known of one page, and the reader's word on it. */
@Composable
internal fun PageSheet(
    page: Int,
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
    close: () -> Unit,
) {
    val ids = MushafUnits.ofPage(page).map { it.id }
    val units = now.record.units.filter { it.id in ids }
    ModalSheet(onDismiss = close, containerColor = AyWaBayanThemeTokens.colors.groupedBackground) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(
                    rememberScrollState(),
                ).padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(
                    Res.string.hifz_place,
                    surahName(MushafUnits.ofPage(page).first().surah),
                    page.toArabicIndicDigits(),
                ),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            for (unit in units) UnitLine(unit, now.today, named = units.size > 1)
            Text(
                stringResource(if (units.isEmpty()) Res.string.hifz_page_set_new else Res.string.hifz_page_set),
                style = MaterialTheme.typography.titleSmall,
            )
            ConnectedChoices(
                Claims.map { stringResource(it.claimLabel) },
                Claims.indexOf(KnownPicks.of(now.record).strengthOf(ids)),
                { index ->
                    // Forgotten first: what the app heard would otherwise count for more than what is said now.
                    val strength = Claims[index]
                    val known =
                        units
                            .map { HifzKnown(it.id, strength, it.from, it.to) }
                            .ifEmpty { ids.map { HifzKnown(it, strength) } }
                    changes.send(HifzCommand.Forget(ids), HifzCommand.Know(known))
                },
            )
            PrimaryButton(
                stringResource(Res.string.hifz_page_open),
                { doors.read(AyahLink(MushafUnits.ofPage(page).first().run { AyahKey(surah, firstAyah) })) },
            )
            if (units.isNotEmpty()) {
                TextButton(
                    onClick = { changes.send(HifzCommand.Forget(ids), then = close) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(Res.string.hifz_page_remove)) }
            }
        }
    }
}

@Composable
private fun UnitLine(
    unit: HifzUnit,
    today: Int,
    named: Boolean,
) {
    val state = unit.state
    val last = state.last?.let { dayText(it, today) }
    val claim = state.claim?.takeIf { state.strength == HifzStrength.UNTESTED }
    val strength = stringResource(state.strength.label)
    val line =
        when {
            last != null -> stringResource(Res.string.hifz_page_last, strength, last)
            claim != null -> stringResource(Res.string.hifz_page_claim, stringResource(claim.label))
            else -> stringResource(Res.string.hifz_never)
        }
    Quiet(if (named) stringResource(Res.string.hifz_cell_state, surahName(unit.mushaf.surah), line) else line)
}

private const val MOST_PAGES = 23
private const val BAR_SHARE = 0.68f
