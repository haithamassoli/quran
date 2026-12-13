package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.practice_enter
import com.haithamassoli.aywabayan.ui.resources.reader_mode
import com.haithamassoli.aywabayan.ui.resources.reader_reading
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_toggle
import com.haithamassoli.aywabayan.ui.study.TafsirModeTitle
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Tafsir is a saved reader preference, while practice is a temporary exercise. */
internal enum class ReaderMode(
    val label: StringResource,
) {
    READING(Res.string.reader_reading),
    PRACTICE(Res.string.practice_enter),
    TAFSIR(Res.string.study_tafsir_mode_toggle),
    ;

    companion object {
        fun current(
            tafsir: Boolean,
            practice: Boolean,
        ) = when {
            tafsir -> TAFSIR
            practice -> PRACTICE
            else -> READING
        }
    }
}

@Composable
internal fun ReaderAwake(setting: StateFlow<Boolean>) {
    val enabled by setting.collectAsStateWithLifecycle()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (enabled && lifecycle == Lifecycle.State.RESUMED) KeepScreenAwake()
}

@Composable
internal fun ModeTitle(
    mode: ReaderMode,
    openTafsirs: () -> Unit,
    choose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = choose) {
            Text(stringResource(mode.label))
            Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.rotate(DOWN))
        }
        if (mode == ReaderMode.TAFSIR) TafsirModeTitle(onClick = openTafsirs, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun ReaderModeSheet(
    selected: ReaderMode,
    onDismiss: () -> Unit,
    select: (ReaderMode) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
            Text(stringResource(Res.string.reader_mode), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.selectableGroup()) {
                ReaderMode.entries.forEach { mode ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(
                            selected = selected == mode,
                            role = Role.RadioButton,
                            onClick = { select(mode) },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected == mode, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(mode.label))
                    }
                }
            }
        }
    }
}

private const val DOWN = 90f
