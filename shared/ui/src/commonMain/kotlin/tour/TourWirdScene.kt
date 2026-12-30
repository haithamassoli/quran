package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.wird.WirdItem
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.wird_hand_hint
import com.haithamassoli.aywabayan.ui.resources.wird_hand_title
import com.haithamassoli.aywabayan.ui.wird.DoneMark
import com.haithamassoli.aywabayan.ui.wird.WirdRow
import com.haithamassoli.aywabayan.ui.wird.icon
import com.haithamassoli.aywabayan.ui.wird.name
import com.haithamassoli.aywabayan.ui.wird.one
import com.haithamassoli.aywabayan.ui.wird.portion
import org.jetbrains.compose.resources.stringResource

/**
 * The page of «وردي»: a row for each wird as the hub draws them, one read in part, one done and one to come, and what
 * a reader would not look for: pages read from a mushaf of their own count too.
 */
@Composable
internal fun WirdScene() {
    Box(Modifier.widthIn(max = SCENE_WIDTH).fillMaxWidth()) {
        PracticeCard(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 34.dp)) {
            Box(Modifier.padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 44.dp)) {
                JoinedRows(Wirds) { item, shape ->
                    val stand = item.stand
                    WirdRow(
                        stand.one.name(),
                        item.portion(),
                        shape,
                        onClick = null,
                        icon = stand.kind.icon,
                        begun = stand.takeIf { it.pending && it.value > 0 },
                        trailing = if (stand.state == WirdState.DONE) ({ DoneMark() }) else null,
                    )
                }
            }
        }
        FloatingNote(
            Res.drawable.ic_add,
            stringResource(Res.string.wird_hand_title),
            stringResource(Res.string.wird_hand_hint),
            Modifier.align(Alignment.BottomEnd),
        )
    }
}

private val Wirds =
    listOf(
        WirdItem(WirdStand(WirdKind.KHATMA, WirdState.DUE, pages = true, value = 8, target = 20), first = 9, last = 20),
        WirdItem(WirdStand(WirdKind.SURAH, WirdState.DONE, pages = true, value = 12, target = 12, surah = 18)),
        WirdItem(WirdStand(WirdKind.TAFSIR, WirdState.DUE, target = 10)),
    )
