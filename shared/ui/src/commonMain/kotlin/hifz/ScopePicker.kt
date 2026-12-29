package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzPages
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.mushaf
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.NumberRangeFields
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.practiceNumber
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_from
import com.haithamassoli.aywabayan.ui.resources.hifz_from_add
import com.haithamassoli.aywabayan.ui.resources.hifz_from_all_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_from_known
import com.haithamassoli.aywabayan.ui.resources.hifz_from_none
import com.haithamassoli.aywabayan.ui.resources.hifz_from_remove
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_from
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_to
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** «من أين؟»: ajza', surahs and pages, several and together. Only those the reader knows something of are there. */
@Composable
internal fun ScopePicker(
    now: HifzNow,
    scope: HifzScope,
    tab: ScopeTab,
    written: PagesWritten,
    open: (ScopeTab) -> Unit,
    change: (HifzScope) -> Unit,
) {
    SectionTitle(Res.string.hifz_from)
    ConnectedChoices(
        ScopeTab.entries.map { stringResource(it.label) },
        tab.ordinal,
        {
            val next = ScopeTab.entries[it]
            // Pages written there are chosen, also by who goes on to pick a surah too.
            val pages = written.known.takeIf { tab == ScopeTab.PAGES && next != tab }
            open(next)
            if (next == ScopeTab.ALL) {
                change(HifzScope())
            } else if (pages != null) {
                change(scope.with(pages))
            }
            if (next != ScopeTab.PAGES) written.clear()
        },
    )
    if (tab != ScopeTab.PAGES) {
        Quiet(stringResource(if (tab == ScopeTab.ALL) Res.string.hifz_from_all_hint else Res.string.hifz_from_known))
    }
    when (tab) {
        ScopeTab.ALL -> {
            Unit
        }

        ScopeTab.JUZS -> {
            JuzGrid(now, scope.juzs) { change(scope.copy(juzs = scope.juzs.toggled(it))) }
        }

        ScopeTab.SURAHS -> {
            SurahChips(
                now.record,
                scope.surahs,
            ) { change(scope.copy(surahs = scope.surahs.toggled(it))) }
        }

        ScopeTab.PAGES -> {
            PagesFields(written) { change(scope.with(it)) }
        }
    }
    Picked(scope, change)
}

private fun List<Int>.toggled(number: Int): List<Int> = if (number in this) this - number else (this + number).sorted()

@Composable
private fun JuzGrid(
    now: HifzNow,
    picked: List<Int>,
    toggle: (Int) -> Unit,
) {
    val known = (1..MushafUnits.JUZS).filter { now.view.juzs[it - 1].known > 0 }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // As many as fit at a size a thumb finds, and each as wide as its share of the row.
        val columns = ((maxWidth + GridGap) / (JuzCell + GridGap)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(GridGap)) {
            for (row in known.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(GridGap)) {
                    for (juz in row) JuzButton(juz, juz in picked, { toggle(juz) }, Modifier.weight(1f))
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun JuzButton(
    juz: Int,
    picked: Boolean,
    toggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = juzName(juz)
    val scheme = MaterialTheme.colorScheme
    Surface(
        checked = picked,
        onCheckedChange = { toggle() },
        shape = RoundedCornerShape(if (picked) 16.dp else 26.dp),
        color = if (picked) scheme.primary else AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        contentColor = if (picked) scheme.onPrimary else AyWaBayanThemeTokens.colors.text,
        modifier = modifier.height(JuzCell).semantics { contentDescription = name },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                juz.toArabicIndicDigits(),
                Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun SurahChips(
    record: HifzRecord,
    picked: List<Int>,
    toggle: (Int) -> Unit,
) {
    val known = remember(record.units) { record.units.map { it.mushaf.surah }.distinct() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (surah in known) {
            val on = surah in picked
            FilterChip(
                selected = on,
                onClick = { toggle(surah) },
                label = { Text(surahName(surah)) },
                leadingIcon =
                    if (on) {
                        { Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                shapes = FilterChipDefaults.shapes(),
            )
        }
    }
}

internal fun HifzScope.with(range: HifzPages) = copy(pages = (pages + range).distinct())

/** The pages being written, before they are added. */
internal class PagesWritten(
    val from: TextFieldState,
    val to: TextFieldState,
    private val record: HifzRecord,
) {
    val pages: HifzPages?
        get() {
            val first = practiceNumber(from.text, Mushaf.PAGE_COUNT)
            // One page is enough to write once.
            val last = if (to.text.isBlank()) first else practiceNumber(to.text, Mushaf.PAGE_COUNT)
            return if (first != null && last != null) HifzPages(minOf(first, last), maxOf(first, last)) else null
        }

    /** [pages] when the reader memorized something there. */
    val known: HifzPages?
        get() = pages?.takeIf { pages -> record.units.any { it.mushaf.page in pages.first..pages.last } }

    fun clear() {
        from.clearText()
        to.clearText()
    }
}

@Composable
internal fun rememberPagesWritten(record: HifzRecord): PagesWritten {
    val from = rememberTextFieldState()
    val to = rememberTextFieldState()
    return remember(record, from, to) { PagesWritten(from, to, record) }
}

@Composable
private fun PagesFields(
    written: PagesWritten,
    add: (HifzPages) -> Unit,
) {
    val known = written.known
    NumberRangeFields(written.from, Res.string.hifz_setup_from, written.to, Res.string.hifz_setup_to)
    if (written.pages != null && known == null) Quiet(stringResource(Res.string.hifz_from_none))
    SecondaryButton(
        stringResource(Res.string.hifz_from_add),
        {
            if (known == null) return@SecondaryButton
            add(known)
            written.clear()
        },
        Modifier.fillMaxWidth(),
        enabled = known != null,
    )
}

/** All that was picked, whichever way, and the way to leave a part of it out. */
@Composable
private fun Picked(
    scope: HifzScope,
    change: (HifzScope) -> Unit,
) {
    if (scope.isEverything) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (juz in scope.juzs) PickedChip(juzName(juz)) { change(scope.copy(juzs = scope.juzs - juz)) }
        for (surah in scope.surahs) {
            PickedChip(stringResource(Res.string.recite_surah, surahName(surah))) {
                change(scope.copy(surahs = scope.surahs - surah))
            }
        }
        for (pages in scope.pages) {
            PickedChip(rangeText(pages.first, pages.last)) { change(scope.copy(pages = scope.pages - pages)) }
        }
    }
}

@Composable
private fun PickedChip(
    name: String,
    remove: () -> Unit,
) {
    val said = stringResource(Res.string.hifz_from_remove, name)
    val scheme = MaterialTheme.colorScheme
    InputChip(
        selected = true,
        onClick = remove,
        label = { Text(name) },
        shapes = InputChipDefaults.shapes(),
        modifier = Modifier.semantics { contentDescription = said },
        trailingIcon = { Icon(painterResource(Res.drawable.ic_study_close), null, Modifier.size(16.dp)) },
        colors =
            InputChipDefaults.inputChipColors(
                selectedContainerColor = scheme.primaryContainer,
                selectedLabelColor = scheme.onPrimaryContainer,
                selectedTrailingIconColor = scheme.onPrimaryContainer,
            ),
    )
}

private val JuzCell = 52.dp
