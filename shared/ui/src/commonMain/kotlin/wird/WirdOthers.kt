package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.joinedShape
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.hifz.MinuteForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_add_to
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_done
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_left
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_open
import com.haithamassoli.aywabayan.ui.resources.wird_not_begun_of
import com.haithamassoli.aywabayan.ui.resources.wird_pause
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import com.haithamassoli.aywabayan.ui.resources.wird_surah_check
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The other wirds of today, «حفظي», which keeps its own count, and the way to add one. */
@Composable
internal fun OtherWirds(
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
    open: (WirdSheet) -> Unit,
) {
    val others = if (now.on.paused) emptyList() else now.on.stands.drop(1)
    val hifz = now.hifz
    // A pause has one thing to do, which is to end it.
    val adds = !now.on.paused
    val count = others.size + (if (hifz == null) 0 else 1) + if (adds) 1 else 0
    // An empty column would still take a gap of its own in the list.
    if (count == 0) return
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        others.forEachIndexed { index, stand ->
            val label = stand.one.name()
            RoundRow(
                label,
                stand.line(),
                onClick = { doors.read(now.goOn(stand)) },
                shape = joinedShape(index, count),
                leading = { RingedIcon(stand.share, stand.kind.icon, mirrored = stand.kind == WirdKind.TAFSIR) },
                trailing = {
                    if (stand.kind == WirdKind.SURAH) {
                        SurahCheck(stand, now.on.read, send)
                    } else {
                        AddButton(stringResource(Res.string.wird_add_to, label)) {
                            open(WirdSheet.Hand(now.today, stand.kind))
                        }
                    }
                },
            )
        }
        if (hifz != null) {
            RoundRow(
                stringResource(Res.string.hifz_title),
                hifz.line(now.on.paused),
                onClick = doors.hifz,
                shape = joinedShape(others.size, count),
                leading = {
                    val share = if (hifz.total == 0) 0f else hifz.done / hifz.total.toFloat()
                    RingedIcon(share, Res.drawable.ic_hifz)
                },
            )
        }
        // In words: a + alone already stands beside each wird, for adding what was read.
        if (adds) AddWirdRow(doors, joinedShape(count - 1, count))
    }
}

/** How far it is, for a row that names it. */
@Composable
internal fun WirdStand.line(): String =
    when (state) {
        WirdState.DUE, WirdState.PART, WirdState.MISSED -> progressText(value, target, pages)
        WirdState.OPEN if value > 0 -> counted(value, formsOf(pages))
        WirdState.OPEN -> unread()
        else -> detail()
    }

@Composable
internal fun HifzToday.line(quiet: Boolean): String =
    when {
        paused || quiet -> stringResource(Res.string.wird_pause)
        total == 0 -> stringResource(Res.string.wird_rest)
        done == total -> stringResource(Res.string.wird_hifz_done)
        minutes == 0 -> stringResource(Res.string.wird_hifz_open)
        done == 0 -> stringResource(Res.string.wird_not_begun_of, counted(minutes, MinuteForms))
        else -> stringResource(Res.string.wird_hifz_left, counted(minutes, MinuteForms))
    }

@Composable
private fun RingedIcon(
    share: Float,
    icon: DrawableResource,
    mirrored: Boolean = false,
) {
    SmallRing(share, 48.dp, 5.dp) {
        val turned = if (mirrored) Modifier.mirroredInRtl() else Modifier
        Icon(painterResource(icon), null, Modifier.size(22.dp).then(turned), tint = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Marks a surah as read on the day [read], or takes the mark back. One the app saw read whole stays checked: there is no
 * mark on it to take.
 */
@Composable
internal fun SurahCheck(
    stand: WirdStand,
    read: WirdDay,
    send: (WirdCommand) -> Unit,
) {
    val surah = stand.surah ?: return
    val scheme = MaterialTheme.colorScheme
    val mark = rememberSurahMark(send)
    val inApp = surah in read.surahs
    val label = stringResource(Res.string.wird_surah_check, surahTitle(surah))
    val checked = inApp || surah in read.handSurahs
    // An empty circle until then: a check in it, however faint, reads as done.
    OutlinedIconToggleButton(
        checked = checked,
        onCheckedChange = { mark(read.day, surah, it) },
        enabled = !inApp,
        shapes = IconButtonDefaults.toggleableShapes(),
        modifier = Modifier.size(48.dp).semantics { contentDescription = label },
        border = if (checked) null else BorderStroke(2.dp, scheme.outline),
        colors =
            IconButtonDefaults.outlinedIconToggleButtonColors(
                checkedContainerColor = scheme.primary,
                checkedContentColor = scheme.onPrimary,
                // Not faint: it is as done as one marked by hand.
                disabledContainerColor = scheme.primary,
                disabledContentColor = scheme.onPrimary,
            ),
    ) { if (checked) Icon(painterResource(Res.drawable.ic_check), null) }
}

@Composable
private fun AddButton(
    label: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.size(48.dp),
        colors =
            IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
            ),
    ) { Icon(painterResource(Res.drawable.ic_add), label) }
}
