package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.previous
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
import com.haithamassoli.aywabayan.ui.resources.hifz_missed
import com.haithamassoli.aywabayan.ui.resources.hifz_missed_none
import com.haithamassoli.aywabayan.ui.resources.hifz_more_closed
import com.haithamassoli.aywabayan.ui.resources.hifz_more_open
import com.haithamassoli.aywabayan.ui.resources.hifz_more_tests
import com.haithamassoli.aywabayan.ui.resources.hifz_more_tests_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_no_history
import com.haithamassoli.aywabayan.ui.resources.hifz_pick
import com.haithamassoli.aywabayan.ui.resources.hifz_pick_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_placement
import com.haithamassoli.aywabayan.ui.resources.hifz_practice
import com.haithamassoli.aywabayan.ui.resources.hifz_practice_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_quick
import com.haithamassoli.aywabayan.ui.resources.hifz_quick_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_result_before
import com.haithamassoli.aywabayan.ui.resources.hifz_score
import com.haithamassoli.aywabayan.ui.resources.hifz_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_line
import com.haithamassoli.aywabayan.ui.resources.hifz_tests_need
import com.haithamassoli.aywabayan.ui.resources.hifz_weak_spots
import com.haithamassoli.aywabayan.ui.resources.hifz_weak_spots_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_weak_spots_none
import com.haithamassoli.aywabayan.ui.resources.ic_expand
import com.haithamassoli.aywabayan.ui.resources.ic_index
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_shuffle
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The tests: three ways in for every reader, a short one in one tap first, then the rest behind one row, and what came
 * of the earlier ones.
 */
@Composable
internal fun ColumnScope.TestsSection(
    now: HifzNow,
    doors: HifzDoors,
) {
    if (now.record.units.isNotEmpty()) {
        QuickTest { doors.open(HifzTestRoute(quickTest)) }
        HifzRow(
            stringResource(Res.string.hifz_pick),
            stringResource(Res.string.hifz_pick_hint),
            onClick = { doors.open(HifzTestSetupRoute(HifzTestKind.JUZ)) },
            leading = { IconTile(Res.drawable.ic_index) },
        )
        HifzRow(
            stringResource(Res.string.hifz_weak_spots),
            stringResource(if (now.weak == 0) Res.string.hifz_weak_spots_none else Res.string.hifz_weak_spots_hint),
            onClick = { doors.read(WeakSpotsLink) },
            leading = { IconTile(Res.drawable.ic_warning) },
            trailing = {
                if (now.weak > 0 && !now.record.plan.quiet) WeakCount(now.weak)
                Chevron()
            },
        )
        MoreTests(doors)
    } else {
        HifzCard {
            Text(stringResource(Res.string.hifz_tests_need), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { doors.open(HifzKnownRoute()) }) { Text(stringResource(Res.string.hifz_empty_add)) }
        }
    }
    History(now, doors)
}

/** The one a reader who is unsure should press: larger than the rest, and it asks for nothing first. */
@Composable
private fun QuickTest(start: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    HifzCard(onClick = start, color = scheme.primary, contentColor = scheme.onPrimary, shape = HeroShape) {
        Row(
            Modifier.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(64.dp).background(scheme.onPrimary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(Res.drawable.ic_recite), null, Modifier.size(32.dp), tint = scheme.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.hifz_quick), style = MaterialTheme.typography.headlineSmallEmphasized)
                Text(stringResource(Res.string.hifz_quick_hint), style = MaterialTheme.typography.bodyLarge)
            }
            Chevron()
        }
    }
}

@Composable
private fun WeakCount(count: Int) {
    val look = HifzStrength.WEAK.look()
    Text(
        counted(count, AyahForms),
        Modifier.background(look.fill, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        color = look.ink,
        style = MaterialTheme.typography.labelLargeEmphasized,
    )
}

/** What a few readers look for, out of the way of the rest until they ask. */
@Composable
private fun MoreTests(doors: HifzDoors) {
    var open by rememberSaveable { mutableStateOf(false) }
    val motion = MaterialTheme.motionScheme
    val turn by animateFloatAsState(if (open) 0f else HALF_TURN, motion.fastSpatialSpec())
    val state = stringResource(if (open) Res.string.hifz_more_open else Res.string.hifz_more_closed)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        HifzRow(
            stringResource(Res.string.hifz_more_tests),
            stringResource(Res.string.hifz_more_tests_hint).takeUnless { open },
            onClick = { open = !open },
            modifier = Modifier.semantics { stateDescription = state },
            shape = if (open) joinedShape(0, MORE_ROWS) else CardShape,
            trailing = { Icon(painterResource(Res.drawable.ic_expand), null, Modifier.size(24.dp).rotate(turn)) },
        )
        AnimatedVisibility(
            open,
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                MoreRow(Res.string.hifz_exam, Res.string.hifz_exam_hint, Res.drawable.ic_star, 1) {
                    doors.open(HifzTestSetupRoute(HifzTestKind.EXAM))
                }
                MoreRow(Res.string.hifz_similar, Res.string.hifz_similar_line, Res.drawable.ic_similar, 2) {
                    doors.open(HifzSimilarRoute())
                }
                MoreRow(
                    Res.string.hifz_practice,
                    Res.string.hifz_practice_hint,
                    Res.drawable.ic_shuffle,
                    MORE_ROWS - 1,
                ) {
                    doors.open(HifzTestSetupRoute(HifzTestKind.PRACTICE))
                }
            }
        }
    }
}

@Composable
private fun MoreRow(
    title: StringResource,
    line: StringResource,
    icon: DrawableResource,
    place: Int,
    open: () -> Unit,
) = HifzRow(
    stringResource(title),
    stringResource(line),
    onClick = open,
    shape = joinedShape(place, MORE_ROWS),
    leading = { IconTile(icon) },
)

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
    JoinedRows(tests.take(SHOWN_TESTS)) { test, shape ->
        HifzRow(
            historyTitle(test),
            stringResource(
                Res.string.hifz_history_line,
                dayText(test.day, now.today),
                counted(test.asked, QuestionForms),
            ),
            onClick = { opened = test.at },
            shape = shape,
            leading = { if (!quiet) Score(test.score) },
        )
    }
    val test = tests.firstOrNull { it.at == opened } ?: return
    ModalSheet(
        onDismiss = { opened = null },
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
    ) {
        SheetTitle(historyTitle(test), Modifier.padding(horizontal = 20.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!quiet) {
                Quiet(stringResource(Res.string.hifz_score, test.score.toArabicIndicDigits()))
                previousScore(tests, test)?.let { Quiet(it) }
            }
            Missed(test, doors)
        }
    }
}

/** «المرة السابقة: ٨٠٪», of the test before [test] about the same thing. */
@Composable
internal fun previousScore(
    tests: List<HifzTest>,
    test: HifzTest,
): String? =
    tests.previous(test)?.let {
        stringResource(
            Res.string.hifz_result_before,
            stringResource(Res.string.hifz_score, it.score.toArabicIndicDigits()),
        )
    }

/** «محاكاة اختبار رسمي · الجزء ٢»; a quick test is about everything, and one of a juz or a surah is named by it alone. */
@Composable
private fun historyTitle(test: HifzTest): String =
    when (test.kind) {
        HifzTestKind.QUICK -> stringResource(test.kind.title)
        HifzTestKind.JUZ -> rangeText(test)
        else -> stringResource(Res.string.hifz_history_line, stringResource(test.kind.title), rangeText(test))
    }

/** What a test was about: a surah, or [rangeText]. */
@Composable
private fun rangeText(test: HifzTest): String =
    test.surah?.let { stringResource(Res.string.recite_surah, surahName(it)) }
        ?: rangeText(test.firstPage, test.lastPage)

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
    JoinedRows(missed) { ayah, shape ->
        HifzRow(recitationPlace(ayah), null, onClick = { doors.read(AyahLink(ayah)) }, shape = shape)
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
            HifzTestKind.JUZ -> Res.string.hifz_pick
            HifzTestKind.EXAM -> Res.string.hifz_exam
            HifzTestKind.PRACTICE -> Res.string.hifz_practice
            HifzTestKind.PLACEMENT -> Res.string.hifz_placement
        }

private const val SHOWN_TESTS = 20
private const val GOOD_SCORE = 80
private val HeroShape = RoundedCornerShape(36.dp)

/** «المزيد من الاختبارات» and the three under it. */
private const val MORE_ROWS = 4
private const val HALF_TURN = 180f
