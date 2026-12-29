package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_known_all
import com.haithamassoli.aywabayan.ui.resources.hifz_known_clear
import com.haithamassoli.aywabayan.ui.resources.hifz_known_edit
import com.haithamassoli.aywabayan.ui.resources.hifz_known_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_known_how
import com.haithamassoli.aywabayan.ui.resources.hifz_known_how_all
import com.haithamassoli.aywabayan.ui.resources.hifz_known_juzs
import com.haithamassoli.aywabayan.ui.resources.hifz_known_next
import com.haithamassoli.aywabayan.ui.resources.hifz_known_pages
import com.haithamassoli.aywabayan.ui.resources.hifz_known_partly
import com.haithamassoli.aywabayan.ui.resources.hifz_known_previous
import com.haithamassoli.aywabayan.ui.resources.hifz_known_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_known_title
import com.haithamassoli.aywabayan.ui.resources.hifz_next
import com.haithamassoli.aywabayan.ui.resources.hifz_not_known
import com.haithamassoli.aywabayan.ui.resources.hifz_page
import com.haithamassoli.aywabayan.ui.resources.hifz_save
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «ماذا تحفظ؟»: the parts of the mushaf the reader knows, by juz, surah or page, and how firmly. The three tabs show
 * one selection, so a reader can take ten ajza' and then drop a surah of them.
 *
 * @param path the answer this follows, on the way to a new plan; `null` to edit what the record has.
 */
@Composable
internal fun KnownScreen(
    path: HifzPath?,
    onBack: () -> Unit,
    onNext: (KnownPicks) -> Unit,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val title = stringResource(if (path == null) Res.string.hifz_known_edit else Res.string.hifz_known_title)
    if (now == null) {
        HifzScaffold(title, onBack) {}
        return
    }
    var saved by rememberSaveable { mutableStateOf(firstPicks(path, now.record).encoded()) }
    val picks = remember(saved) { KnownPicks.decoded(saved) }
    var tab by rememberSaveable { mutableStateOf(KnownTab.JUZS) }
    var last by rememberSaveable { mutableStateOf<Int?>(null) }
    val previous by produceState<IntRange?>(null) { value = viewModel.previousPlan() }
    val change = { next: KnownPicks -> saved = next.encoded() }
    val tabs = @Composable {
        KnownTabs(tab) {
            tab = it
            last = null
        }
    }
    val answers: @Composable ColumnScope.() -> Unit = {
        StrengthCard(picks, tab, last, change)
        PrimaryButton(
            if (path == null) stringResource(Res.string.hifz_save) else nextLabel(picks, tab),
            enabled = path == null || picks.units.isNotEmpty(),
            onClick = {
                if (path == null) {
                    viewModel.changes.send(*picks.changes(now.record).toTypedArray(), then = onBack)
                } else {
                    onNext(picks)
                }
            },
        )
    }
    val grid = @Composable { modifier: Modifier ->
        KnownGrid(tab, picks, previous, modifier) { next, touched ->
            last = touched
            change(next)
        }
    }
    if (LocalWindowShape.current.sideways) {
        HifzFrame(title, onBack) { padding ->
            GridBeside(grid, Modifier.padding(padding)) {
                tabs()
                answers()
            }
        }
    } else {
        HifzFrame(title, onBack, header = tabs, foot = answers) { padding ->
            grid(Modifier.padding(padding).padding(horizontal = ColumnEdge))
        }
    }
}

/** Above and below each other, the tabs and the answers leave a phone on its side no room for the cells of [grid]. */
@Composable
private fun GridBeside(
    grid: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val columns = hifzColumns()
    Row(
        modifier.fillMaxSize().padding(horizontal = ColumnEdge),
        horizontalArrangement = Arrangement.spacedBy(columns.gap),
    ) {
        grid(Modifier.weight(columns.first))
        Column(
            Modifier.weight(columns.second).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun KnownTabs(
    tab: KnownTab,
    choose: (KnownTab) -> Unit,
) {
    ConnectedChoices(
        KnownTab.entries.map { stringResource(it.label) },
        tab.ordinal,
        { choose(KnownTab.entries[it]) },
    )
}

/** Someone who finished the Quran takes parts away from all of it; everyone else adds to what the record has. */
private fun firstPicks(
    path: HifzPath?,
    record: HifzRecord,
): KnownPicks {
    val known = KnownPicks.of(record)
    return if (path == HifzPath.MAINTAIN) KnownPicks(KnownPicks.everything.units + known.units) else known
}

/** [change] takes the new selection, with the number of the cell just added: its strength is asked next. */
@Composable
private fun KnownGrid(
    tab: KnownTab,
    picks: KnownPicks,
    previous: IntRange?,
    modifier: Modifier = Modifier,
    change: (KnownPicks, Int?) -> Unit,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            GridCells.Adaptive(tab.cell),
            Modifier.widthIn(max = HifzWidth - ColumnEdge * 2).fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
            verticalArrangement = Arrangement.spacedBy(GridGap),
        ) {
            item(key = "chips", span = { GridItemSpan(maxLineSpan) }) {
                Shortcuts(previous) { change(it, null) }
            }
            items(tab.count, key = { "$tab-$it" }, contentType = { tab }) { index ->
                val number = index + 1
                val ids = remember(tab, number) { tab.units(number) }
                Cell(tab.name(number), tab.short(number), ids, picks) {
                    change(picks.toggled(ids), number.takeIf { !picks.holds(ids) })
                }
            }
        }
    }
}

internal enum class KnownTab(
    val label: StringResource,
    val cell: Dp,
    val count: Int,
) {
    JUZS(Res.string.hifz_known_juzs, 52.dp, MushafUnits.JUZS),
    SURAHS(Res.string.hifz_known_surahs, 104.dp, Surahs.all.size),
    PAGES(Res.string.hifz_known_pages, 52.dp, Mushaf.PAGE_COUNT),
    ;

    fun units(number: Int): List<Int> =
        when (this) {
            JUZS -> MushafUnits.ofJuz(number)
            SURAHS -> MushafUnits.ofSurah(number)
            PAGES -> MushafUnits.ofPage(number)
        }.map { it.id }

    fun short(number: Int): String = if (this == SURAHS) surahName(number) else number.toArabicIndicDigits()

    @Composable
    fun name(number: Int): String =
        when (this) {
            JUZS -> juzName(number)
            SURAHS -> surahName(number)
            PAGES -> stringResource(Res.string.hifz_page, number.toArabicIndicDigits())
        }
}

@Composable
private fun Shortcuts(
    previous: IntRange?,
    change: (KnownPicks) -> Unit,
) {
    Column {
        Hint(stringResource(Res.string.hifz_known_hint))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceButton(Res.string.hifz_known_all) { change(KnownPicks.everything) }
            if (previous != null) {
                ChoiceButton(Res.string.hifz_known_previous) {
                    change(KnownPicks().toggled(previous.flatMap(MushafUnits::ofPage).map { it.id }))
                }
            }
            ChoiceButton(Res.string.hifz_known_clear) { change(KnownPicks()) }
        }
    }
}

@Composable
private fun ChoiceButton(
    label: StringResource,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(stringResource(label)) }
}

/** A cell takes the colour of its strength. One of which only a part is known is outlined, not filled. */
@Composable
private fun Cell(
    name: String,
    short: String,
    ids: List<Int>,
    picks: KnownPicks,
    toggle: () -> Unit,
) {
    val held = ids.count { it in picks.units }
    val whole = held == ids.size
    val strength = if (whole) picks.strengthOf(ids) ?: HifzStrength.UNTESTED else null
    val look = strength.look()
    val scheme = MaterialTheme.colorScheme
    val state =
        when {
            held == 0 -> stringResource(Res.string.hifz_not_known)
            !whole -> stringResource(Res.string.hifz_known_partly)
            else -> stringResource(checkNotNull(strength).claimLabel)
        }
    val sure = strength != null && strength != HifzStrength.UNTESTED
    Surface(
        checked = whole,
        onCheckedChange = { toggle() },
        shape = RoundedCornerShape(if (whole) 26.dp else 14.dp),
        color = if (strength == HifzStrength.UNTESTED) scheme.primaryContainer else look.fill,
        contentColor = AyWaBayanThemeTokens.colors.text,
        border =
            when {
                sure -> BorderStroke(1.dp, look.ink)
                held > 0 -> BorderStroke(2.dp, scheme.primary)
                else -> null
            },
        modifier =
            Modifier.heightIn(min = 52.dp).semantics {
                contentDescription = name
                stateDescription = state
            },
    ) {
        Box(Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Text(
                short,
                Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** How firm the last thing touched is, or all of it when nothing was touched yet. */
@Composable
private fun StrengthCard(
    picks: KnownPicks,
    tab: KnownTab,
    last: Int?,
    change: (KnownPicks) -> Unit,
) {
    if (picks.units.isEmpty()) return
    val ids = last?.let(tab::units) ?: picks.units.keys
    RoundCard {
        Text(
            if (last == null) {
                stringResource(Res.string.hifz_known_how_all)
            } else {
                stringResource(Res.string.hifz_known_how, tab.name(last))
            },
            style = MaterialTheme.typography.titleSmall,
        )
        ConnectedChoices(
            Claims.map { stringResource(it.claimLabel) },
            Claims.indexOf(picks.strengthOf(ids)),
            { change(picks.graded(ids, Claims[it])) },
        )
    }
}

@Composable
private fun nextLabel(
    picks: KnownPicks,
    tab: KnownTab,
): String {
    val whole = remember(picks, tab) { (1..tab.count).count { picks.holds(tab.units(it)) } }
    // Half a juz is not «no juz»: then the pages say it.
    val pages =
        remember(picks) {
            picks.units.keys
                .map { MushafUnits.all[it].page }
                .distinct()
                .size
        }
    return when {
        pages == 0 -> stringResource(Res.string.hifz_next)
        whole == 0 || tab == KnownTab.PAGES -> stringResource(Res.string.hifz_known_next, counted(pages, PageForms))
        tab == KnownTab.JUZS -> stringResource(Res.string.hifz_known_next, counted(whole, JuzForms))
        else -> stringResource(Res.string.hifz_known_next, counted(whole, SurahForms))
    }
}
