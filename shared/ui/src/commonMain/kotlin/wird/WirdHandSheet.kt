package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdOn
import com.haithamassoli.aywabayan.core.wird.toComplete
import com.haithamassoli.aywabayan.core.wird.undone
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.MinuteForms
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.surahName
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import com.haithamassoli.aywabayan.ui.resources.wird_added
import com.haithamassoli.aywabayan.ui.resources.wird_alert_and
import com.haithamassoli.aywabayan.ui.resources.wird_answer_undo
import com.haithamassoli.aywabayan.ui.resources.wird_hand_add
import com.haithamassoli.aywabayan.ui.resources.wird_hand_already
import com.haithamassoli.aywabayan.ui.resources.wird_hand_complete
import com.haithamassoli.aywabayan.ui.resources.wird_hand_hint
import com.haithamassoli.aywabayan.ui.resources.wird_hand_hint_day
import com.haithamassoli.aywabayan.ui.resources.wird_hand_juz
import com.haithamassoli.aywabayan.ui.resources.wird_hand_plus
import com.haithamassoli.aywabayan.ui.resources.wird_hand_remove
import com.haithamassoli.aywabayan.ui.resources.wird_hand_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_hand_title
import com.haithamassoli.aywabayan.ui.resources.wird_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_pages
import com.haithamassoli.aywabayan.ui.resources.wird_surah_check
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** What was read away from the app, in pages or in minutes, on today or on a day before it. */
@Composable
internal fun HandSheet(
    now: WirdShown,
    asked: WirdSheet.Hand,
    send: (WirdCommand) -> Unit,
    close: () -> Unit,
) {
    val tafsir = asked.kind == WirdKind.TAFSIR
    val day = asked.day
    val on = remember(now, day) { wirdOn(now.record, day, now.today) }
    var pages by rememberSaveable { mutableStateOf(on.stands.find { it.kind == asked.kind }?.pages == true) }
    var amount by rememberSaveable(pages) { mutableStateOf(if (pages) 1 else FIRST_MINUTES) }
    val added = rememberAdded(send)
    val add: (WirdCommand.Add) -> Unit = {
        close()
        added(it)
    }
    WirdSheetFrame(
        stringResource(if (tafsir) Res.string.wird_hand_tafsir else Res.string.wird_hand_title),
        if (day == now.today) {
            stringResource(Res.string.wird_hand_hint)
        } else {
            stringResource(Res.string.wird_hand_hint_day, dateText(day, now.today))
        },
        close,
        lead = {
            if (!tafsir) {
                ConnectedChoices(
                    listOf(stringResource(Res.string.wird_pages), stringResource(Res.string.wird_minutes)),
                    if (pages) 0 else 1,
                    { pages = it == 0 },
                )
            }
        },
    ) {
        val most = if (pages) Mushaf.PAGE_COUNT else MOST_MINUTES
        WirdStepper(
            amount,
            unitText(amount, pages),
            1..most,
            coarse = !pages,
        ) { amount = it }
        QuickAmounts(pages) { amount = (if (amount == 1) it else amount + it).coerceAtMost(most) }
        HandButtons(on.rest(now, asked.kind), { add(handOf(day, tafsir, pages, amount)) }, add)
        ByHand(on.read, tafsir) {
            close()
            send(it)
        }
    }
}

private fun handOf(
    day: Int,
    tafsir: Boolean,
    pages: Boolean,
    amount: Int,
): WirdCommand.Add =
    when {
        tafsir -> WirdCommand.Add(day, tafsir = amount)
        pages -> WirdCommand.Add(day, pages = amount)
        else -> WirdCommand.Add(day, minutes = amount)
    }

/** What is left of today's portion, to be added in one tap. A day that is over is not completed after the fact. */
private fun WirdOn.rest(
    now: WirdShown,
    kind: WirdKind,
): WirdCommand.Add? =
    when {
        day != now.today || paused -> {
            null
        }

        kind == WirdKind.TAFSIR -> {
            stands
                .find { it.kind == kind && it.pending }
                ?.let { WirdCommand.Add(day, tafsir = it.left) }
        }

        else -> {
            now.record.toComplete(day)
        }
    }

@Composable
private fun HandButtons(
    rest: WirdCommand.Add?,
    add: () -> Unit,
    complete: (WirdCommand.Add) -> Unit,
) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(stringResource(Res.string.wird_hand_add), add, Modifier.weight(1f).fillMaxHeight())
        if (rest != null) {
            SecondaryButton(
                stringResource(Res.string.wird_hand_complete),
                { complete(rest) },
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

/** Large steps, for who read a juz. */
@Composable
private fun QuickAmounts(
    pages: Boolean,
    add: (Int) -> Unit,
) {
    val amounts = if (pages) QuickPages else QuickMinutes
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (amount in amounts) {
            Surface(
                onClick = { add(amount) },
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp),
                color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
                contentColor = AyWaBayanThemeTokens.colors.text,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        if (pages && amount == PAGES_IN_JUZ) {
                            stringResource(Res.string.wird_hand_juz)
                        } else {
                            stringResource(Res.string.wird_hand_plus, amount.toArabicIndicDigits())
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/** What the day already has by hand, and the way to take it back. */
@Composable
private fun ByHand(
    read: WirdDay,
    tafsir: Boolean,
    remove: (WirdCommand.Add) -> Unit,
) {
    val said = read.byHand(tafsir) ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Hint(stringResource(Res.string.wird_hand_already, said), Modifier.weight(1f))
        val all =
            if (tafsir) {
                WirdCommand.Add(read.day, tafsir = -read.handTafsir)
            } else {
                WirdCommand.Add(read.day, pages = -read.handPages, minutes = -read.handMinutes)
            }
        TextButton(onClick = { remove(all) }) { Text(stringResource(Res.string.wird_hand_remove)) }
    }
}

/** «٥ صفحات»، «٥ صفحات و١٠ دقائق», or `null` when nothing was added by hand. */
@Composable
internal fun WirdDay.byHand(tafsir: Boolean): String? {
    val parts =
        if (tafsir) {
            listOf(handTafsir to MinuteForms)
        } else {
            listOf(handPages to PageForms, handMinutes to MinuteForms)
        }
    val said = parts.filter { it.first > 0 }.map { (n, forms) -> counted(n, forms) }
    return said.reduceOrNull { all, next -> stringResource(Res.string.wird_alert_and, all, next) }
}

/** Sends an amount and says so over the screen, where it can still be taken back. */
@Composable
private fun rememberAdded(send: (WirdCommand) -> Unit): (WirdCommand.Add) -> Unit {
    val notices = LocalNotices.current
    return { command ->
        send(command)
        notices?.scope?.launch {
            val amounts =
                listOf(
                    command.pages to formsAfter(pages = true),
                    command.minutes + command.tafsir to formsAfter(pages = false),
                ).filter { it.first > 0 }
                    .map { (n, forms) -> getString(forms.of(n), n.toArabicIndicDigits()) }
            val parts = amounts + command.surahs.map { getString(Res.string.recite_surah, surahName(it)) }
            val said = parts.reduce { all, next -> getString(Res.string.wird_alert_and, all, next) }
            // «أضفت سورة الملك» would read as a surah added to the wirds.
            val done = if (amounts.isEmpty()) Res.string.wird_surah_check else Res.string.wird_added
            notices.say(getString(done, said), getString(Res.string.wird_answer_undo)) {
                send(command.undone())
            }
        }
    }
}

/** Marks a surah of a day as read, which is said and can be undone as any amount, or takes its mark back at once. */
@Composable
internal fun rememberSurahMark(send: (WirdCommand) -> Unit): (day: Int, surah: Int, read: Boolean) -> Unit {
    val added = rememberAdded(send)
    return { day, surah, read ->
        val mark = WirdCommand.Add(day, surahs = listOf(surah))
        if (read) added(mark) else send(mark.undone())
    }
}

private const val FIRST_MINUTES = 10
internal const val MOST_MINUTES = 600
internal const val PAGES_IN_JUZ = 20
private val QuickPages = listOf(5, 10, PAGES_IN_JUZ)
private val QuickMinutes = listOf(5, 10, 30)
