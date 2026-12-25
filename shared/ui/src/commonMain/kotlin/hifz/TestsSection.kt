package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.navigation.HifzKnownRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzSimilarRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzTestRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzTestSetupRoute
import com.haithamassoli.aywabayan.ui.navigation.WeakSpotsLink
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_empty_add
import com.haithamassoli.aywabayan.ui.resources.hifz_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_exam_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_history
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.hifz_juz_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_juz_exam_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_missed
import com.haithamassoli.aywabayan.ui.resources.hifz_missed_none
import com.haithamassoli.aywabayan.ui.resources.hifz_no_history
import com.haithamassoli.aywabayan.ui.resources.hifz_placement
import com.haithamassoli.aywabayan.ui.resources.hifz_practice
import com.haithamassoli.aywabayan.ui.resources.hifz_practice_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_quick
import com.haithamassoli.aywabayan.ui.resources.hifz_quick_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_line
import com.haithamassoli.aywabayan.ui.resources.hifz_tests_need
import com.haithamassoli.aywabayan.ui.resources.hifz_weak_spots
import com.haithamassoli.aywabayan.ui.resources.hifz_weak_spots_hint
import com.haithamassoli.aywabayan.ui.resources.ic_index
import com.haithamassoli.aywabayan.ui.resources.ic_shuffle
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The tests: a short one in one tap, four with choices of their own, and what came of the earlier ones. */
@Composable
internal fun ColumnScope.TestsSection(
    now: HifzNow,
    doors: HifzDoors,
) {
    val scheme = MaterialTheme.colorScheme
    val known = now.record.units.isNotEmpty()
    if (known) {
        HifzCard(
            onClick = { doors.open(HifzTestRoute(quickTest)) },
            color = scheme.primary,
            contentColor = scheme.onPrimary,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.hifz_quick), style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(stringResource(Res.string.hifz_quick_hint), style = MaterialTheme.typography.bodyMedium)
                }
                Chevron()
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(Res.drawable.ic_index, Res.string.hifz_juz_exam, Res.string.hifz_juz_exam_hint) {
                doors.open(HifzTestSetupRoute(HifzTestKind.JUZ))
            }
            Tile(Res.drawable.ic_star, Res.string.hifz_exam, Res.string.hifz_exam_hint) {
                doors.open(HifzTestSetupRoute(HifzTestKind.EXAM))
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(Res.drawable.ic_warning, Res.string.hifz_weak_spots, Res.string.hifz_weak_spots_hint) {
                doors.read(WeakSpotsLink)
            }
            Tile(Res.drawable.ic_shuffle, Res.string.hifz_practice, Res.string.hifz_practice_hint) {
                doors.open(HifzTestSetupRoute(HifzTestKind.PRACTICE))
            }
        }
        HifzRow(
            stringResource(Res.string.hifz_similar),
            stringResource(Res.string.hifz_similar_line),
            onClick = { doors.open(HifzSimilarRoute()) },
            leading = { IconTile(Res.drawable.ic_similar) },
        )
    } else {
        HifzCard {
            Text(stringResource(Res.string.hifz_tests_need), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { doors.open(HifzKnownRoute()) }) { Text(stringResource(Res.string.hifz_empty_add)) }
        }
    }
    History(now, doors)
}

@Composable
private fun RowScope.Tile(
    icon: DrawableResource,
    title: StringResource,
    line: StringResource,
    onClick: () -> Unit,
) {
    HifzCard(Modifier.weight(1f).fillMaxHeight(), onClick) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(title),
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(line),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun History(
    now: HifzNow,
    doors: HifzDoors,
) {
    val tests = now.record.tests
    SectionTitle(Res.string.hifz_history)
    if (tests.isEmpty()) {
        Quiet(stringResource(Res.string.hifz_no_history))
        return
    }
    val quiet = now.record.plan.quiet
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        tests.take(SHOWN_TESTS).forEachIndexed { index, test ->
            HifzRow(
                stringResource(
                    Res.string.hifz_history_line,
                    stringResource(test.kind.title),
                    rangeText(test.firstPage, test.lastPage),
                ),
                stringResource(
                    Res.string.hifz_history_line,
                    dayText(test.day, now.today),
                    counted(test.asked, QuestionForms),
                ),
                onClick = { opened = test.at },
                shape = joinedShape(index, minOf(tests.size, SHOWN_TESTS)),
                leading = { if (!quiet) Score(test.score) },
            )
        }
    }
    val test = tests.firstOrNull { it.at == opened } ?: return
    ModalSheet(
        onDismiss = { opened = null },
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
    ) {
        SheetTitle(
            stringResource(test.kind.title),
            Modifier.padding(horizontal = 20.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Missed(test, doors)
        }
    }
}

/** The ayahs a test found wanting; each opens on its page. */
@Composable
internal fun Missed(
    test: HifzTest,
    doors: HifzDoors,
) {
    val missed = remember(test) { test.missed.mapNotNull(AyahKey::parse) }
    if (missed.isEmpty()) {
        Quiet(stringResource(Res.string.hifz_missed_none))
        return
    }
    SectionTitle(Res.string.hifz_missed)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        missed.forEachIndexed { index, ayah ->
            HifzRow(
                recitationPlace(ayah),
                null,
                onClick = { doors.read(AyahLink(ayah)) },
                shape = joinedShape(index, missed.size),
            )
        }
    }
}

@Composable
private fun Score(score: Int) {
    val look = (if (score >= GOOD_SCORE) HifzStrength.STRONG else HifzStrength.FAIR).look()
    Box(
        Modifier.size(44.dp).background(look.fill, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(score.toArabicIndicDigits(), style = MaterialTheme.typography.titleSmallEmphasized)
    }
}

internal val HifzTestKind.title: StringResource
    get() =
        when (this) {
            HifzTestKind.QUICK -> Res.string.hifz_quick
            HifzTestKind.JUZ -> Res.string.hifz_juz_exam
            HifzTestKind.EXAM -> Res.string.hifz_exam
            HifzTestKind.PRACTICE -> Res.string.hifz_practice
            HifzTestKind.PLACEMENT -> Res.string.hifz_placement
        }

private const val SHOWN_TESTS = 20
private const val GOOD_SCORE = 80
