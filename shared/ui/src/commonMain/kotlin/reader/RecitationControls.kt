package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.recite
import com.haithamassoli.aywabayan.ui.resources.recite_added
import com.haithamassoli.aywabayan.ui.resources.recite_ain_hamza
import com.haithamassoli.aywabayan.ui.resources.recite_at
import com.haithamassoli.aywabayan.ui.resources.recite_cancel
import com.haithamassoli.aywabayan.ui.resources.recite_dad_dal
import com.haithamassoli.aywabayan.ui.resources.recite_dhal_zay
import com.haithamassoli.aywabayan.ui.resources.recite_finishing
import com.haithamassoli.aywabayan.ui.resources.recite_free_intro
import com.haithamassoli.aywabayan.ui.resources.recite_from
import com.haithamassoli.aywabayan.ui.resources.recite_ghunna
import com.haithamassoli.aywabayan.ui.resources.recite_h_ha
import com.haithamassoli.aywabayan.ui.resources.recite_intro
import com.haithamassoli.aywabayan.ui.resources.recite_kha_ha
import com.haithamassoli.aywabayan.ui.resources.recite_listening
import com.haithamassoli.aywabayan.ui.resources.recite_loading
import com.haithamassoli.aywabayan.ui.resources.recite_long_vowel
import com.haithamassoli.aywabayan.ui.resources.recite_madd
import com.haithamassoli.aywabayan.ui.resources.recite_missing
import com.haithamassoli.aywabayan.ui.resources.recite_other_letter
import com.haithamassoli.aywabayan.ui.resources.recite_place
import com.haithamassoli.aywabayan.ui.resources.recite_preparing
import com.haithamassoli.aywabayan.ui.resources.recite_privacy
import com.haithamassoli.aywabayan.ui.resources.recite_qaf_kaf
import com.haithamassoli.aywabayan.ui.resources.recite_qalqalah
import com.haithamassoli.aywabayan.ui.resources.recite_retry
import com.haithamassoli.aywabayan.ui.resources.recite_sad_sin
import com.haithamassoli.aywabayan.ui.resources.recite_searching
import com.haithamassoli.aywabayan.ui.resources.recite_shadda
import com.haithamassoli.aywabayan.ui.resources.recite_shin_sin
import com.haithamassoli.aywabayan.ui.resources.recite_short_vowel
import com.haithamassoli.aywabayan.ui.resources.recite_skipped
import com.haithamassoli.aywabayan.ui.resources.recite_start
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import com.haithamassoli.aywabayan.ui.resources.recite_ta_ta
import com.haithamassoli.aywabayan.ui.resources.recite_tafkheem
import com.haithamassoli.aywabayan.ui.resources.recite_tha_sin
import com.haithamassoli.aywabayan.ui.resources.recite_title
import com.haithamassoli.aywabayan.ui.resources.recite_to
import com.haithamassoli.aywabayan.ui.resources.recite_vowel_length
import com.haithamassoli.aywabayan.ui.resources.recite_wrong
import com.haithamassoli.aywabayan.ui.resources.recite_zha_dhal
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A system permission prompt can pause the activity. Only leaving the foreground cancels a pending start, and a take
 * unless the reader lets it listen with the phone locked.
 */
@Composable
internal fun RecitationDialogs(
    state: Recitation,
    engine: Reciter,
) {
    DisposableEffect(state, engine) { onDispose(state::close) }
    val scope = rememberCoroutineScope()
    var away by remember(state) { mutableStateOf<Job?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        state.leaveScreen()
        away = scope.launch { state.finishWhenSilent() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { away?.cancel() }
    when (state.phase) {
        Phase.INTRO -> RecitationIntro(state.proposal.first != null, state::close) { state.accept(engine) }
        Phase.CHOOSING -> ChoosePassage(state.passages, state::close) { state.start(engine, it) }
        Phase.FAILED -> RecitationFailure(state)
        Phase.REVIEW -> ReportSheet(state, engine)
        else -> Unit
    }
}

/** Shown once: what a take does, what it downloads, and that the voice stays on the device and for how long. */
@Composable
private fun RecitationIntro(
    range: Boolean,
    close: () -> Unit,
    start: () -> Unit,
) {
    RecitationDialog(close, start) {
        Text(stringResource(if (range) Res.string.recite_intro else Res.string.recite_free_intro))
    }
}

@Composable
private fun ChoosePassage(
    passages: List<Passage>,
    close: () -> Unit,
    start: (Passage) -> Unit,
) {
    var range by remember(passages) { mutableStateOf(passages.firstOrNull()) }
    val selected = range ?: return
    RecitationDialog(close, { start(selected) }) {
        Text(stringResource(Res.string.recite_intro))
        PassagePicker(passages.first { it.surah == selected.surah }, passages, selected) { range = it }
    }
}

@Composable
private fun RecitationFailure(state: Recitation) {
    FailureDialog(Res.string.recite, state.failure, Res.string.recite_retry, state::close) {
        state.close()
        state.choose()
    }
}

/** What comes before a take, or before «تتبّع التلاوة»: what it does ([content]) over what becomes of the voice. */
@Composable
internal fun RecitationDialog(
    close: () -> Unit,
    start: () -> Unit,
    title: StringResource = Res.string.recite_title,
    privacy: StringResource = Res.string.recite_privacy,
    startLabel: StringResource = Res.string.recite_start,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppDialog(
        textContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = close,
        iconContentColor = AyWaBayanThemeTokens.colors.tint,
        icon = { Icon(painterResource(Res.drawable.ic_recite), null) },
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content()
                Text(stringResource(privacy), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(shapes = ButtonDefaults.shapes(), onClick = start) { Text(stringResource(startLabel)) }
        },
        dismissButton = {
            TextButton(
                shapes = ButtonDefaults.shapes(),
                onClick = close,
            ) { Text(stringResource(Res.string.recite_cancel)) }
        },
    )
}

@Composable
private fun PassagePicker(
    page: Passage,
    passages: List<Passage>,
    selected: Passage,
    change: (Passage) -> Unit,
) {
    val surahName: @Composable (Passage) -> String = {
        stringResource(Res.string.recite_surah, AyahKey(it.surah, it.from).surahInfo.nameArabic)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (passages.size == 1) {
            Text(surahName(page), style = MaterialTheme.typography.titleMedium)
        } else {
            Choice(page, passages, surahName, change)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Choice(
                selected.from,
                page.from..selected.to,
                { stringResource(Res.string.recite_from, it.toArabicIndicDigits()) },
            ) {
                change(selected.copy(from = it))
            }
            Choice(
                selected.to,
                selected.from..page.to,
                { stringResource(Res.string.recite_to, it.toArabicIndicDigits()) },
            ) {
                change(selected.copy(to = it))
            }
        }
    }
}

@Composable
internal fun recitationPlace(key: AyahKey) =
    stringResource(Res.string.recite_place, key.surahInfo.nameArabic, key.ayah.toArabicIndicDigits())

@Composable
internal fun status(state: Recitation): String {
    val percent = (state.progress * PERCENT).toInt()
    val ayah = state.current?.ayah
    return when {
        state.phase == Phase.FINISHING -> {
            stringResource(Res.string.recite_finishing)
        }

        state.phase == Phase.LOADING && percent in 1 until PERCENT -> {
            stringResource(Res.string.recite_loading, percent.toArabicIndicDigits())
        }

        state.phase == Phase.LOADING -> {
            stringResource(Res.string.recite_preparing)
        }

        ayah == null -> {
            stringResource(if (state.recognized) Res.string.recite_searching else Res.string.recite_listening)
        }

        else -> {
            stringResource(Res.string.recite_at, ayah.surahInfo.nameArabic, ayah.ayah.toArabicIndicDigits())
        }
    }
}

/** An error class this table does not know, from a later engine, still reads as a difference in the word. */
internal fun warningLabel(kind: String) = WARNING_LABELS[kind] ?: Res.string.recite_wrong

/**
 * Tilawa's error classes. The consonant classes name groups of letters from neighbouring makharij, and any two of a
 * group heard for each other share the class, so each label lists the whole group. A `short_vowel` can also be a
 * missing vowel, not only a different one.
 */
private val WARNING_LABELS =
    mapOf(
        "wrong_word" to Res.string.recite_wrong,
        "skipped_passage" to Res.string.recite_skipped,
        "omitted_word" to Res.string.recite_missing,
        "added_word" to Res.string.recite_added,
        "short_vowel" to Res.string.recite_short_vowel,
        "long_vowel" to Res.string.recite_long_vowel,
        "vowel_length" to Res.string.recite_vowel_length,
        "consonant_qaf_kaf" to Res.string.recite_qaf_kaf,
        "consonant_sad_sin" to Res.string.recite_sad_sin,
        "consonant_dad_dal" to Res.string.recite_dad_dal,
        "consonant_ta_ta" to Res.string.recite_ta_ta,
        "consonant_h_ha" to Res.string.recite_h_ha,
        "consonant_ain_hamza" to Res.string.recite_ain_hamza,
        "consonant_dhal_zay" to Res.string.recite_dhal_zay,
        "consonant_tha_sin" to Res.string.recite_tha_sin,
        "consonant_zha_dhal" to Res.string.recite_zha_dhal,
        "consonant_kha_ha" to Res.string.recite_kha_ha,
        "consonant_shin_sin" to Res.string.recite_shin_sin,
        "consonant_other" to Res.string.recite_other_letter,
        "missing_shadda" to Res.string.recite_shadda,
        "madd_natural" to Res.string.recite_madd,
        "tafkheem" to Res.string.recite_tafkheem,
        "ghunna" to Res.string.recite_ghunna,
        "qalqalah" to Res.string.recite_qalqalah,
    )

private const val PERCENT = 100
