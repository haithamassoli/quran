package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.previous
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.Chevron
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.joinedShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.navigation.HifzKnownRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzSimilarRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzTestRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzTestSetupRoute
import com.haithamassoli.aywabayan.ui.navigation.WeakSpotsLink
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_customise
import com.haithamassoli.aywabayan.ui.resources.hifz_empty_add
import com.haithamassoli.aywabayan.ui.resources.hifz_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_exam_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_history
import com.haithamassoli.aywabayan.ui.resources.hifz_history_all
import com.haithamassoli.aywabayan.ui.resources.hifz_history_less
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.hifz_juz_or_surah
import com.haithamassoli.aywabayan.ui.resources.hifz_missed
import com.haithamassoli.aywabayan.ui.resources.hifz_missed_none
import com.haithamassoli.aywabayan.ui.resources.hifz_no_history
import com.haithamassoli.aywabayan.ui.resources.hifz_other
import com.haithamassoli.aywabayan.ui.resources.hifz_placement
import com.haithamassoli.aywabayan.ui.resources.hifz_practice
import com.haithamassoli.aywabayan.ui.resources.hifz_quick
import com.haithamassoli.aywabayan.ui.resources.hifz_quick_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_quick_start
import com.haithamassoli.aywabayan.ui.resources.hifz_result_before
import com.haithamassoli.aywabayan.ui.resources.hifz_score
import com.haithamassoli.aywabayan.ui.resources.hifz_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_line
import com.haithamassoli.aywabayan.ui.resources.hifz_tests_need
import com.haithamassoli.aywabayan.ui.resources.hifz_weak_spots
import com.haithamassoli.aywabayan.ui.resources.hifz_weak_spots_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_weak_spots_none
import com.haithamassoli.aywabayan.ui.resources.ic_refresh
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.ic_tune
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The tests: one that begins at a tap, those made ready for this reader, their own, and the rest; then what came of the
 * earlier ones. Beside each other where the window is wide.
 */
@Composable
internal fun TestsSection(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
) {
    // Out here, as turning the phone moves the parts and each would forget its own.
    var all by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    val history = @Composable { History(now, doors, all, { all = it }, opened) { opened = it } }
    if (now.record.units.isEmpty()) {
        RoundCard {
            Text(stringResource(Res.string.hifz_tests_need), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { doors.open(HifzKnownRoute()) }) { Text(stringResource(Res.string.hifz_empty_add)) }
        }
        history()
        return
    }
    val start =
        @Composable {
            QuickTest(doors)
            ReadyTests(now, doors)
        }
    val rest =
        @Composable {
            OwnTests(now, changes, doors, deleting) { deleting = it }
            OtherTests(now, doors)
            history()
        }
    if (LocalWindowShape.current.wide) {
        val columns = hifzColumns()
        Row(horizontalArrangement = Arrangement.spacedBy(columns.gap)) {
            Column(Modifier.weight(columns.first), Arrangement.spacedBy(8.dp)) { start() }
            Column(Modifier.weight(columns.second), Arrangement.spacedBy(8.dp)) { rest() }
        }
    } else {
        start()
        rest()
    }
}

/**
 * The one a reader who is unsure should press: larger than the rest, and it asks for nothing first. The button beside
 * it is for those who want to choose.
 */
@Composable
private fun QuickTest(doors: HifzDoors) {
    val scheme = MaterialTheme.colorScheme
    val customise = stringResource(Res.string.hifz_customise)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        RoundCard(
            Modifier.weight(1f),
            onClick = { doors.open(HifzTestRoute(quickTest)) },
            color = scheme.primary,
            contentColor = scheme.onPrimary,
            shape = RoundedCornerShape(topStart = Hero, bottomStart = Hero, topEnd = Seam, bottomEnd = Seam),
        ) {
            Row(
                Modifier.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(56.dp).background(scheme.onPrimary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_study_play),
                        null,
                        Modifier.size(30.dp),
                        tint = scheme.primary,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.hifz_quick_start),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                    Text(stringResource(Res.string.hifz_quick_hint), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Surface(
            onClick = { doors.open(HifzTestSetupRoute(HifzTestKind.PRACTICE)) },
            shape = RoundedCornerShape(topStart = Seam, bottomStart = Seam, topEnd = Hero, bottomEnd = Hero),
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            modifier =
                Modifier.width(72.dp).fillMaxHeight().semantics {
                    role = Role.Button
                    contentDescription = customise
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(Res.drawable.ic_tune), null, Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun OtherTests(
    now: HifzNow,
    doors: HifzDoors,
) {
    SectionTitle(Res.string.hifz_other)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        RoundRow(
            stringResource(Res.string.hifz_exam),
            stringResource(Res.string.hifz_exam_hint),
            onClick = { doors.open(HifzTestSetupRoute(HifzTestKind.EXAM)) },
            shape = joinedShape(0, OTHER_ROWS),
            leading = { IconTile(Res.drawable.ic_star) },
        )
        RoundRow(
            stringResource(Res.string.hifz_similar),
            stringResource(Res.string.hifz_similar_line),
            onClick = { doors.open(HifzSimilarRoute()) },
            shape = joinedShape(1, OTHER_ROWS),
            leading = { IconTile(Res.drawable.ic_similar) },
        )
        RoundRow(
            stringResource(Res.string.hifz_weak_spots),
            stringResource(if (now.weak == 0) Res.string.hifz_weak_spots_none else Res.string.hifz_weak_spots_hint),
            onClick = { doors.read(WeakSpotsLink) },
            shape = joinedShape(2, OTHER_ROWS),
            leading = { IconTile(Res.drawable.ic_refresh) },
            trailing = {
                if (now.weak > 0 && !now.record.plan.quiet) WeakCount(now.weak)
                Chevron()
            },
        )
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

@Composable
private fun History(
    now: HifzNow,
    doors: HifzDoors,
    all: Boolean,
    showAll: (Boolean) -> Unit,
    opened: Long?,
    open: (Long?) -> Unit,
) {
    val tests = now.record.tests
    if (tests.isEmpty()) {
        SectionTitle(Res.string.hifz_history)
        Quiet(stringResource(Res.string.hifz_no_history))
        return
    }
    val quiet = now.record.plan.quiet
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SectionTitle(Res.string.hifz_history) }
        if (tests.size > LAST_TESTS) {
            TextButton(onClick = { showAll(!all) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(if (all) Res.string.hifz_history_less else Res.string.hifz_history_all))
            }
        }
    }
    JoinedRows(if (all) tests else tests.take(LAST_TESTS)) { test, shape ->
        RoundRow(
            historyTitle(test),
            stringResource(
                Res.string.hifz_history_line,
                dayText(test.day, now.today),
                counted(test.asked, QuestionForms),
            ),
            onClick = { open(test.at) },
            shape = shape,
            leading = { if (!quiet) Score(test.score) },
        )
    }
    val test = tests.firstOrNull { it.at == opened } ?: return
    ModalSheet(
        onDismiss = { open(null) },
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

/**
 * «محاكاة اختبار رسمي · الجزء ٢», or the name the reader gave it; a quick test is about everything, and one of a juz or
 * a surah is named by it alone.
 */
@Composable
internal fun historyTitle(test: HifzTest): String {
    val name = test.name
    return when {
        name != null -> name
        test.kind == HifzTestKind.QUICK -> stringResource(test.kind.title)
        test.kind == HifzTestKind.JUZ -> rangeText(test)
        else -> stringResource(Res.string.hifz_history_line, stringResource(test.kind.title), rangeText(test))
    }
}

/** What a test was about: the parts the reader chose, a surah, or [rangeText]. */
@Composable
private fun rangeText(test: HifzTest): String {
    val surah = test.surah
    return when {
        test.scope != null -> scopeText(test.scope)
        surah != null -> stringResource(Res.string.recite_surah, surahName(surah))
        else -> rangeText(test.firstPage, test.lastPage)
    }
}

/** The ayahs a test found wanting; each opens on its page. */
@Composable
private fun Missed(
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
        RoundRow(recitationPlace(ayah), null, onClick = { doors.read(AyahLink(ayah)) }, shape = shape)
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
            HifzTestKind.JUZ -> Res.string.hifz_juz_or_surah
            HifzTestKind.EXAM -> Res.string.hifz_exam
            HifzTestKind.PRACTICE -> Res.string.hifz_practice
            HifzTestKind.PLACEMENT -> Res.string.hifz_placement
        }

private const val LAST_TESTS = 3
private const val GOOD_SCORE = 80
private const val OTHER_ROWS = 3
private val Hero = 36.dp
private val Seam = 10.dp
