package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.HifzRow
import com.haithamassoli.aywabayan.ui.hifz.IconTile
import com.haithamassoli.aywabayan.ui.hifz.joinedShape
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_pages_map
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_reading
import com.haithamassoli.aywabayan.ui.resources.wird_start_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_start_hint
import com.haithamassoli.aywabayan.ui.resources.wird_start_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_start_later
import com.haithamassoli.aywabayan.ui.resources.wird_start_reading
import com.haithamassoli.aywabayan.ui.resources.wird_start_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_start_title
import com.haithamassoli.aywabayan.ui.resources.wird_tafsir
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The four wirds to begin with, each on its way with one tap: what suits the reader is found by reading, not asked. */
@Composable
internal fun ColumnScope.WirdStart(
    now: WirdShown,
    send: (WirdCommand, () -> Unit) -> Unit,
    doors: WirdDoors,
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WirdRing(START_SHARE, Modifier.padding(bottom = 8.dp).size(112.dp), stroke = 9.dp)
        Text(
            stringResource(Res.string.wird_start_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmallEmphasized,
        )
        Text(
            stringResource(Res.string.wird_start_hint),
            Modifier.padding(horizontal = 16.dp),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
    WirdChoices(now, WirdKind.entries, { send(it) {} }, doors)
    Text(
        stringResource(Res.string.wird_start_later),
        Modifier.fillMaxWidth().padding(top = 8.dp),
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}

/** [kinds] to begin with one tap, and «الحفظ» while it has no plan. */
@Composable
internal fun WirdChoices(
    now: WirdShown,
    kinds: List<WirdKind>,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
) {
    // The reading first: it is the one most begin with, and the khatma counts on top of it.
    val offered = kinds.sortedBy { FirstOffered.indexOf(it) }
    val count = offered.size + if (now.hifz == null) 1 else 0
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        offered.forEachIndexed { index, kind ->
            HifzRow(
                stringResource(kind.label),
                stringResource(kind.start),
                onClick = { send(kind.begin(now.today)) },
                shape = joinedShape(index, count),
                leading = { IconTile(kind.icon, mirrored = kind == WirdKind.TAFSIR) },
                trailing = {
                    Icon(
                        painterResource(Res.drawable.ic_add),
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
            )
        }
        if (now.hifz == null) {
            HifzRow(
                stringResource(Res.string.wird_hifz),
                stringResource(Res.string.wird_start_hifz),
                onClick = doors.hifz,
                shape = joinedShape(count - 1, count),
                leading = { IconTile(Res.drawable.ic_pages_map) },
            )
        }
    }
}

internal val WirdKind.label: StringResource
    get() =
        when (this) {
            WirdKind.READING -> Res.string.wird_reading
            WirdKind.KHATMA -> Res.string.wird_khatma
            WirdKind.TAFSIR -> Res.string.wird_tafsir
        }

internal val WirdKind.icon: DrawableResource
    get() =
        when (this) {
            WirdKind.READING -> Res.drawable.ic_menu_book
            WirdKind.KHATMA -> Res.drawable.ic_history
            WirdKind.TAFSIR -> Res.drawable.ic_reader_tafsir
        }

private val WirdKind.start: StringResource
    get() =
        when (this) {
            WirdKind.READING -> Res.string.wird_start_reading
            WirdKind.KHATMA -> Res.string.wird_start_khatma
            WirdKind.TAFSIR -> Res.string.wird_start_tafsir
        }

private fun WirdKind.begin(today: Int): WirdCommand =
    when (this) {
        WirdKind.READING -> WirdCommand.Goal(this, WirdUnit.MINUTES, List(DAYS_IN_WEEK) { READING_MINUTES })
        WirdKind.KHATMA -> WirdCommand.Khatma(WirdKhatmaPlan(end = today + DAYS_IN_MONTH - 1), today)
        WirdKind.TAFSIR -> WirdCommand.Goal(this, WirdUnit.MINUTES, List(DAYS_IN_WEEK) { TAFSIR_MINUTES })
    }

private val FirstOffered = listOf(WirdKind.READING, WirdKind.KHATMA, WirdKind.TAFSIR)
internal const val DAYS_IN_WEEK = 7
internal const val DAYS_IN_MONTH = 30
internal const val READING_MINUTES = 15
internal const val TAFSIR_MINUTES = 10
private const val START_SHARE = 0.75f
