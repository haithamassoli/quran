package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTotals
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.navigation.CompareLink
import com.haithamassoli.aywabayan.ui.navigation.HifzKnownRoute
import com.haithamassoli.aywabayan.ui.reader.DockIcon
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_active
import com.haithamassoli.aywabayan.ui.resources.hifz_active_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_active_none
import com.haithamassoli.aywabayan.ui.resources.hifz_empty_add
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.hifz_last_test
import com.haithamassoli.aywabayan.ui.resources.hifz_legend
import com.haithamassoli.aywabayan.ui.resources.hifz_nothing_known
import com.haithamassoli.aywabayan.ui.resources.hifz_round_days
import com.haithamassoli.aywabayan.ui.resources.hifz_score
import com.haithamassoli.aywabayan.ui.resources.hifz_spot
import com.haithamassoli.aywabayan.ui.resources.hifz_spot_compare
import com.haithamassoli.aywabayan.ui.resources.hifz_spots
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import org.jetbrains.compose.resources.stringResource

/** How the memorization stands: how much, how firm, the map of its pages and where it slips. */
@Composable
internal fun ColumnScope.ProgressSection(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
) {
    val view = now.view
    val quiet = now.record.plan.quiet
    var page by rememberSaveable { mutableStateOf<Int?>(null) }
    if (view.totals.known == 0) {
        HifzCard {
            Text(stringResource(Res.string.hifz_nothing_known), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { doors.open(HifzKnownRoute()) }) { Text(stringResource(Res.string.hifz_empty_add)) }
        }
        return
    }
    if (!quiet) {
        Totals(view.totals)
        Figures(now)
    }
    PageMap(view) { page = it }
    if (!quiet) Spots(now, doors)
    page?.let { PageSheet(it, now, changes, doors) { page = null } }
}

@Composable
private fun Totals(totals: HifzTotals) {
    val scheme = MaterialTheme.colorScheme
    HifzCard(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
        Text(counted(totals.known, PageForms), style = MaterialTheme.typography.headlineMediumEmphasized)
        if (totals.roundDays > 0) {
            Text(
                stringResource(Res.string.hifz_round_days, counted(totals.roundDays, DayForms)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val parts = totals.parts()
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(14.dp)
                .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for ((strength, count) in parts) {
                Box(
                    Modifier
                        .weight(count.toFloat())
                        .fillMaxHeight()
                        .background(strength.look().tone, RoundedCornerShape(5.dp)),
                )
            }
        }
        FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            for ((strength, count) in parts) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).background(strength.look().tone, CircleShape))
                    Text(
                        stringResource(
                            Res.string.hifz_legend,
                            stringResource(strength.label),
                            count.toArabicIndicDigits(),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

private fun HifzTotals.parts(): List<Pair<HifzStrength, Int>> =
    listOf(
        HifzStrength.STRONG to strong,
        HifzStrength.FAIR to fair,
        HifzStrength.WEAK to weak,
        HifzStrength.LOST to lost,
        HifzStrength.UNTESTED to untested,
    ).filter { it.second > 0 }

@Composable
private fun Figures(now: HifzNow) {
    val test = now.record.tests.firstOrNull()
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val days = now.view.activeDays
        Figure(
            if (days == 0) {
                stringResource(Res.string.hifz_active_none)
            } else {
                stringResource(Res.string.hifz_active, counted(days, DayForms))
            },
            stringResource(Res.string.hifz_active_hint),
        )
        if (test != null) {
            val range = rangeText(test.firstPage, test.lastPage)
            Figure(
                stringResource(Res.string.hifz_score, test.score.toArabicIndicDigits()),
                stringResource(Res.string.hifz_history_line, stringResource(Res.string.hifz_last_test), range),
            )
        }
    }
}

@Composable
private fun RowScope.Figure(
    value: String,
    line: String,
) {
    HifzCard(Modifier.weight(1f).fillMaxHeight()) {
        Text(value, style = MaterialTheme.typography.titleMediumEmphasized)
        Text(line, color = AyWaBayanThemeTokens.colors.secondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

/** Where the reader stumbles most: a tap opens the ayah, the button beside it what resembles it. */
@Composable
private fun Spots(
    now: HifzNow,
    doors: HifzDoors,
) {
    val spots = now.view.spots
    if (spots.isEmpty()) return
    SectionTitle(Res.string.hifz_spots)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        spots.forEachIndexed { index, spot ->
            val ayah = AyahKey(spot.surah, spot.ayah)
            HifzRow(
                recitationPlace(ayah),
                stringResource(Res.string.hifz_spot, counted(spot.times, TimesForms), dayText(spot.last, now.today)),
                onClick = { doors.read(AyahLink(ayah)) },
                shape = joinedShape(index, spots.size),
                trailing = {
                    DockIcon(
                        Res.drawable.ic_similar,
                        stringResource(Res.string.hifz_spot_compare),
                        { doors.read(CompareLink(ayah)) },
                        AyWaBayanThemeTokens.colors.tint,
                    )
                },
            )
        }
    }
}
