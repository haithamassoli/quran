package com.haithamassoli.aywabayan.ui.saved

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.DialogTextField
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_star_outline
import com.haithamassoli.aywabayan.ui.resources.saved_add_note
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.saved_confirm_delete
import com.haithamassoli.aywabayan.ui.resources.saved_delete_note
import com.haithamassoli.aywabayan.ui.resources.saved_edit_note
import com.haithamassoli.aywabayan.ui.resources.saved_error
import com.haithamassoli.aywabayan.ui.resources.saved_save
import com.haithamassoli.aywabayan.ui.resources.saved_star
import com.haithamassoli.aywabayan.ui.resources.saved_unstar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Keep the editor and its draft open until Room has committed the change. */
internal class SavedEdits(
    private val repository: SavedAyahRepository,
    private val scope: CoroutineScope,
) {
    var busy by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    fun save(
        key: AyahKey,
        note: String?,
        done: () -> Unit = {},
    ) = write(done) { repository.save(key, note) }

    fun remove(
        entry: SavedAyah,
        done: () -> Unit = {},
    ) = write(done) { repository.remove(entry) }

    private fun write(
        done: () -> Unit,
        action: suspend () -> Unit,
    ) {
        if (busy) return
        busy = true
        failed = false
        scope.launch {
            try {
                action()
                done()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun rememberSavedEdits(repository: SavedAyahRepository): SavedEdits {
    val scope = rememberCoroutineScope()
    return remember(repository, scope) { SavedEdits(repository, scope) }
}

@Composable
internal fun SavedActions(key: AyahKey) {
    val repository = koinInject<SavedAyahRepository>()
    val edits = rememberSavedEdits(repository)
    val entries by remember(key, repository) { repository.forAyah(key) }.collectAsStateWithLifecycle(null)
    val loaded = entries ?: return
    val star = loaded.firstOrNull { it.note == null }
    val note = loaded.firstOrNull { it.note != null }
    var editing by rememberSaveable(key) { mutableStateOf(false) }
    GroupedCard {
        CardRow(
            // Filled while the ayah is a favorite, like its marker on the page; outlined while the row would add it.
            icon = painterResource(if (star == null) Res.drawable.ic_star_outline else Res.drawable.ic_star),
            title = stringResource(if (star == null) Res.string.saved_star else Res.string.saved_unstar),
            onClick = { if (star == null) edits.save(key, null) else edits.remove(star) },
        )
        CardDivider()
        CardRow(
            icon = painterResource(Res.drawable.ic_note),
            title = stringResource(if (note == null) Res.string.saved_add_note else Res.string.saved_edit_note),
            onClick = { editing = true },
        )
        if (edits.failed && !editing) Text(stringResource(Res.string.saved_error))
    }
    if (editing) NoteDialog(key, note, edits) { editing = false }
}

@Composable
internal fun NoteDialog(
    key: AyahKey,
    entry: SavedAyah?,
    edits: SavedEdits,
    dismiss: () -> Unit,
) {
    val draft = key(key) { rememberTextFieldState(entry?.note.orEmpty()) }
    var deleting by rememberSaveable(key) { mutableStateOf(false) }
    val cancel = {
        when {
            edits.busy -> Unit
            deleting -> deleting = false
            else -> dismiss()
        }
    }
    val reference = key.arabicReference()
    val label = if (entry == null) Res.string.saved_add_note else Res.string.saved_edit_note
    AlertDialog(
        onDismissRequest = cancel,
        title = {
            Text(if (deleting) stringResource(Res.string.saved_confirm_delete, reference) else reference)
        },
        text = {
            Column {
                if (!deleting) {
                    DialogTextField(
                        state = draft,
                        label = stringResource(label),
                        enabled = !edits.busy,
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 7),
                    )
                    if (entry != null) {
                        DeleteNoteButton(enabled = !edits.busy) { deleting = true }
                    }
                }
                if (edits.failed) Text(stringResource(Res.string.saved_error))
            }
        },
        confirmButton = {
            if (deleting && entry != null) {
                DeleteNoteButton(enabled = !edits.busy) { edits.remove(entry, dismiss) }
            } else {
                TextButton(
                    onClick = { edits.save(key, draft.text.toString(), dismiss) },
                    shapes = ButtonDefaults.shapes(),
                    enabled = draft.text.isNotBlank() && !edits.busy,
                ) {
                    Text(stringResource(Res.string.saved_save))
                }
            }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = cancel, enabled = !edits.busy) {
                Text(stringResource(Res.string.saved_cancel))
            }
        },
    )
}

@Composable
private fun DeleteNoteButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        enabled = enabled,
    ) {
        Text(stringResource(Res.string.saved_delete_note))
    }
}
