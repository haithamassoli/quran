package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_stop
import com.haithamassoli.aywabayan.ui.resources.recite_added
import com.haithamassoli.aywabayan.ui.resources.recite_at
import com.haithamassoli.aywabayan.ui.resources.recite_cancel
import com.haithamassoli.aywabayan.ui.resources.recite_due
import com.haithamassoli.aywabayan.ui.resources.recite_finishing
import com.haithamassoli.aywabayan.ui.resources.recite_free
import com.haithamassoli.aywabayan.ui.resources.recite_free_intro
import com.haithamassoli.aywabayan.ui.resources.recite_from
import com.haithamassoli.aywabayan.ui.resources.recite_intro
import com.haithamassoli.aywabayan.ui.resources.recite_listening
import com.haithamassoli.aywabayan.ui.resources.recite_live
import com.haithamassoli.aywabayan.ui.resources.recite_loading
import com.haithamassoli.aywabayan.ui.resources.recite_missing
import com.haithamassoli.aywabayan.ui.resources.recite_place
import com.haithamassoli.aywabayan.ui.resources.recite_preparing
import com.haithamassoli.aywabayan.ui.resources.recite_privacy
import com.haithamassoli.aywabayan.ui.resources.recite_range
import com.haithamassoli.aywabayan.ui.resources.recite_searching
import com.haithamassoli.aywabayan.ui.resources.recite_similar
import com.haithamassoli.aywabayan.ui.resources.recite_skipped
import com.haithamassoli.aywabayan.ui.resources.recite_start
import com.haithamassoli.aywabayan.ui.resources.recite_stop
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import com.haithamassoli.aywabayan.ui.resources.recite_title
import com.haithamassoli.aywabayan.ui.resources.recite_to
import com.haithamassoli.aywabayan.ui.resources.recite_wrong
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** A system permission prompt can pause the activity. Only leaving the foreground cancels a pending start. */
@Composable
internal fun RecitationDialogs(state: Recitation) {
    val engine = rememberReciter()
    DisposableEffect(state, engine) { onDispose(state::close) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { state.interrupt() }
    when (state.phase) {
        Phase.CHOOSING -> ChoosePassage(state.passages, state::close) { state.start(engine, it) }
        Phase.FAILED -> ResultDialog(state, failed = true)
        Phase.REVIEW -> ResultDialog(state, failed = false)
        else -> Unit
    }
}

@Composable
private fun ChoosePassage(
    passages: List<Passage>,
    close: () -> Unit,
    start: (Passage?) -> Unit,
) {
    var free by remember { mutableStateOf(true) }
    var selected by remember(passages) { mutableStateOf(passages.firstOrNull()) }
    AlertDialog(
        textContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = close,
        iconContentColor = AyWaBayanThemeTokens.colors.tint,
        icon = { Icon(painterResource(Res.drawable.ic_recite), null) },
        title = { Text(stringResource(Res.string.recite_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (passages.isNotEmpty()) {
                    ConnectedChoices(
                        labels =
                            listOf(
                                stringResource(Res.string.recite_free),
                                stringResource(Res.string.recite_range),
                            ),
                        selectedIndex = if (free) 0 else 1,
                        onSelect = { free = it == 0 },
                    )
                }
                Text(stringResource(if (free) Res.string.recite_free_intro else Res.string.recite_intro))
                AnimatedVisibility(!free) {
                    selected?.let { range ->
                        val page = passages.first { it.surah == range.surah }
                        PassagePicker(page, passages, range) { selected = it }
                    }
                }
                Text(stringResource(Res.string.recite_privacy), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(shapes = ButtonDefaults.shapes(), onClick = {
                start(if (free) null else selected)
            }) { Text(stringResource(Res.string.recite_start)) }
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
private fun <T> Choice(
    selected: T,
    values: Iterable<T>,
    label: @Composable (T) -> String,
    change: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            shapes = ButtonDefaults.shapes(),
            onClick = { open = true },
            contentPadding = PaddingValues(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AyWaBayanThemeTokens.colors.tint),
        ) {
            Text(label(selected))
            Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.rotate(DOWN).size(18.dp))
        }
        DropdownMenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            val options = values.toList()
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                options.forEachIndexed { index, value ->
                    SelectableDropdownMenuItem(
                        selected = selected == value,
                        shapes = MenuDefaults.itemShape(index, options.size),
                        text = { Text(label(value)) },
                        onClick = {
                            open = false
                            change(value)
                        },
                    )
                }
            }
        }
    }
}

/** Replace the stepping controls while the microphone owns the page. Stop stays reachable during a long take. */
@Composable
internal fun RecitationBar(state: Recitation) {
    val colors = AyWaBayanThemeTokens.colors
    val listening = state.phase == Phase.LISTENING
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (listening) {
            Icon(painterResource(Res.drawable.ic_recite), null, Modifier.padding(8.dp), tint = colors.redText)
        } else {
            LoadingIndicator(Modifier.padding(8.dp).size(20.dp))
        }
        LiveStatus(state, Modifier.weight(1f))
        if (listening) {
            Button(shapes = ButtonDefaults.shapes(), onClick = state::stop) {
                Icon(painterResource(Res.drawable.ic_study_stop), null)
                Text(stringResource(Res.string.recite_stop))
            }
        } else {
            TextButton(
                shapes = ButtonDefaults.shapes(),
                onClick = state::close,
            ) { Text(stringResource(Res.string.recite_cancel)) }
        }
    }
}

/** The stop button stays put, including when there are more candidates than fit across the bar. */
@Composable
private fun LiveStatus(
    state: Recitation,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val listening = state.phase == Phase.LISTENING
    val latest = state.latest
    val warning = state.warnings[latest]
    var showing by remember(latest, warning) { mutableStateOf(warning != null) }
    LaunchedEffect(latest, warning) {
        if (showing) {
            delay(NOTICE_MILLIS)
            showing = false
        }
    }
    Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        when {
            listening && showing && warning != null -> {
                val label = if (warning.provisional) Res.string.recite_due else warningLabel(warning.kind)
                Text(stringResource(label), color = colors.redText, style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(
                        Res.string.recite_live,
                        recitationPlace(warning.word.ayah),
                        warning.word.word.toArabicIndicDigits(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            listening && state.candidates.isNotEmpty() -> {
                Text(stringResource(Res.string.recite_similar), style = MaterialTheme.typography.labelMedium)
                val places = state.candidates.map { recitationPlace(it) }
                Text(
                    places.joinToString("  ·  "),
                    Modifier.horizontalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.tint,
                )
            }

            else -> {
                Text(
                    status(state),
                    color = colors.text,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun recitationPlace(key: AyahKey) =
    stringResource(Res.string.recite_place, key.surahInfo.nameArabic, key.ayah.toArabicIndicDigits())

@Composable
private fun status(state: Recitation): String {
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

internal fun warningLabel(kind: String) =
    when (kind) {
        "skipped_passage" -> Res.string.recite_skipped
        "omitted_word" -> Res.string.recite_missing
        "added_word" -> Res.string.recite_added
        else -> Res.string.recite_wrong
    }

private const val NOTICE_MILLIS = 4000L
private const val DOWN = 90f
private const val PERCENT = 100
