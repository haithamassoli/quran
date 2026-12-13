package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.practice_auto
import com.haithamassoli.aywabayan.ui.resources.practice_auto_hint
import com.haithamassoli.aywabayan.ui.resources.practice_awake
import com.haithamassoli.aywabayan.ui.resources.practice_ayah_hint
import com.haithamassoli.aywabayan.ui.resources.practice_ayah_title
import com.haithamassoli.aywabayan.ui.resources.practice_back
import com.haithamassoli.aywabayan.ui.resources.practice_cancel
import com.haithamassoli.aywabayan.ui.resources.practice_default_color
import com.haithamassoli.aywabayan.ui.resources.practice_example
import com.haithamassoli.aywabayan.ui.resources.practice_faster
import com.haithamassoli.aywabayan.ui.resources.practice_mark_hint
import com.haithamassoli.aywabayan.ui.resources.practice_mark_label
import com.haithamassoli.aywabayan.ui.resources.practice_mark_title
import com.haithamassoli.aywabayan.ui.resources.practice_marks
import com.haithamassoli.aywabayan.ui.resources.practice_more
import com.haithamassoli.aywabayan.ui.resources.practice_next
import com.haithamassoli.aywabayan.ui.resources.practice_no_marks
import com.haithamassoli.aywabayan.ui.resources.practice_peek_hint
import com.haithamassoli.aywabayan.ui.resources.practice_peek_title
import com.haithamassoli.aywabayan.ui.resources.practice_play
import com.haithamassoli.aywabayan.ui.resources.practice_reset
import com.haithamassoli.aywabayan.ui.resources.practice_seconds
import com.haithamassoli.aywabayan.ui.resources.practice_skip
import com.haithamassoli.aywabayan.ui.resources.practice_slower
import com.haithamassoli.aywabayan.ui.resources.practice_start
import com.haithamassoli.aywabayan.ui.resources.practice_tour
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PracticeDialogs(
    dialog: PracticeDialog?,
    practice: Memorization,
    navigate: (Int) -> Unit,
    open: (PracticeDialog?) -> Unit,
) {
    practice.choosingColor?.let { word ->
        ModalBottomSheet(onDismissRequest = { practice.choosingColor = null }) {
            MarkPalette(practice.markColor(word)) {
                practice.mark(word, it)
                practice.choosingColor = null
            }
        }
        return
    }
    if (dialog == null) return
    val close = {
        if (!practice.options.introduced) practice.configure(practice.options.copy(introduced = true))
        open(null)
    }
    ModalBottomSheet(onDismissRequest = close) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (dialog) {
                PracticeDialog.TOUR -> {
                    Tour(practice, close)
                }

                PracticeDialog.SPEED -> {
                    Speed(practice, close)
                }

                PracticeDialog.MARKS -> {
                    Marks(practice) {
                        close()
                        navigate(it)
                    }
                }

                PracticeDialog.OPTIONS -> {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(stringResource(Res.string.practice_more), style = MaterialTheme.typography.titleLarge)
                        Awake(practice)
                        Text(stringResource(Res.string.practice_default_color))
                        MarkPalette(
                            practice.options.defaultColor,
                        ) { practice.configure(practice.options.copy(defaultColor = it)) }
                        TextButton(
                            onClick = { open(PracticeDialog.MARKS) },
                        ) { Text(stringResource(Res.string.practice_marks)) }
                        TextButton(onClick = {
                            practice.reset()
                            close()
                        }) { Text(stringResource(Res.string.practice_reset)) }
                        TextButton(
                            onClick = { open(PracticeDialog.TOUR) },
                        ) { Text(stringResource(Res.string.practice_tour)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Awake(practice: Memorization) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(Res.string.practice_awake), Modifier.weight(1f))
        Switch(practice.options.keepAwake, { practice.configure(practice.options.copy(keepAwake = it)) })
    }
}

private val steps =
    listOf(
        Res.string.practice_peek_title to Res.string.practice_peek_hint,
        Res.string.practice_mark_title to Res.string.practice_mark_hint,
        Res.string.practice_ayah_title to Res.string.practice_ayah_hint,
    )

@Composable
private fun Tour(
    practice: Memorization,
    close: () -> Unit,
) {
    var index by remember { mutableIntStateOf(0) }
    val (title, hint) = steps[index]
    val last = index == steps.lastIndex
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = close) { Text(stringResource(Res.string.practice_skip)) }
        }
        Demo(index)
        Text(stringResource(hint))
        if (last) Awake(practice)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TextButton(enabled = index > 0, onClick = { index-- }) { Text(stringResource(Res.string.practice_back)) }
            Text("\u200E${(index + 1).toArabicIndicDigits()} / ${steps.size.toArabicIndicDigits()}")
            Button(onClick = { if (last) close() else index++ }) {
                Text(stringResource(if (last) Res.string.practice_start else Res.string.practice_next))
            }
        }
    }
}

@Composable
private fun Demo(index: Int) {
    val colors = AyWaBayanThemeTokens.colors
    var visible by remember(index) { mutableStateOf(false) }
    LaunchedEffect(index) {
        while (true) {
            delay(DEMO_WAIT)
            visible = true
            delay(DEMO_PEEK)
            visible = false
        }
    }
    Row(
        Modifier.fillMaxWidth().background(colors.quranBackground, RoundedCornerShape(16.dp)).padding(18.dp),
        Arrangement.SpaceEvenly,
        Alignment.CenterVertically,
    ) {
        stringResource(Res.string.practice_example).split(" ").forEachIndexed { position, word ->
            val shown = visible && (index == steps.lastIndex || position == 1)
            val marked = index == 1 && position == 1 && visible
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    word,
                    color = if (shown) colors.quranText else androidx.compose.ui.graphics.Color.Transparent,
                    style = MaterialTheme.typography.titleMedium,
                )
                androidx.compose.material3.HorizontalDivider(
                    Modifier.width(42.dp),
                    thickness = 2.dp,
                    color = if (marked) colors.bookmarkOrange.icon else colors.separator,
                )
            }
        }
    }
}

@Composable
private fun Speed(
    practice: Memorization,
    close: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var tenths by remember { mutableIntStateOf(practice.options.tenths) }
        Text(stringResource(Res.string.practice_auto), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(Res.string.practice_auto_hint))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            PracticeButton(Res.string.practice_slower, "+") { tenths = (tenths + 1).coerceAtMost(MAX_TENTHS) }
            val seconds = (tenths / TENTHS_PER_SECOND).toString().removeSuffix(".0").withArabicIndicDigits()
            Text(stringResource(Res.string.practice_seconds, seconds))
            PracticeButton(Res.string.practice_faster, "−") { tenths = (tenths - 1).coerceAtLeast(1) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Button(onClick = {
                practice.configure(practice.options.copy(tenths = tenths))
                practice.playing = true
                close()
            }) { Text(stringResource(Res.string.practice_play)) }
            TextButton(onClick = close) { Text(stringResource(Res.string.practice_cancel)) }
        }
    }
}

@Composable
private fun Marks(
    practice: Memorization,
    navigate: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val marks = practice.options.marks
        Text(stringResource(Res.string.practice_marks), style = MaterialTheme.typography.titleLarge)
        if (marks.isEmpty()) Text(stringResource(Res.string.practice_no_marks))
        LazyColumn(Modifier.heightIn(max = 400.dp)) {
            items(marks.keys.toList()) { key ->
                val ayah = AyahKey.parse(key.substringBeforeLast(':')) ?: return@items
                TextButton(onClick = { navigate(marks.getValue(key).page) }) {
                    MarkDot(marks.getValue(key).color)
                    Text(
                        stringResource(
                            Res.string.practice_mark_label,
                            ayah.surahInfo.nameArabic,
                            ayah.ayah.toArabicIndicDigits(),
                            key.substringAfterLast(':').withArabicIndicDigits(),
                        ),
                    )
                }
            }
        }
    }
}

private const val DEMO_WAIT = 700L
private const val DEMO_PEEK = 2000L
private const val MAX_TENTHS = 50
private const val TENTHS_PER_SECOND = 10.0
