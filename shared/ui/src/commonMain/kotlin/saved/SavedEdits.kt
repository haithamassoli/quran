package com.haithamassoli.aywabayan.ui.saved

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.components.ActionTile
import com.haithamassoli.aywabayan.ui.designsystem.components.ActionTiles
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.DialogTextField
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.ic_note_outline
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_star_outline
import com.haithamassoli.aywabayan.ui.resources.saved_add_note
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.saved_confirm_delete
import com.haithamassoli.aywabayan.ui.resources.saved_delete_note
import com.haithamassoli.aywabayan.ui.resources.saved_edit_note
import com.haithamassoli.aywabayan.ui.resources.saved_error
import com.haithamassoli.aywabayan.ui.resources.saved_favorites
import com.haithamassoli.aywabayan.ui.resources.saved_note
import com.haithamassoli.aywabayan.ui.resources.saved_save
import com.haithamassoli.aywabayan.ui.resources.saved_star
import com.haithamassoli.aywabayan.ui.resources.saved_unstar
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_heading
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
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

    /** Saves the favorite ([note] `null`) or the note of the ayah [key], or of its tafsir [source]. */
    fun save(
        key: AyahKey,
        note: String?,
        source: String? = null,
        failed: () -> Unit = {},
        done: () -> Unit = {},
    ) = write(done, failed) { repository.save(key, note, source) }

    fun remove(
        entry: SavedAyah,
        failed: () -> Unit = {},
        done: () -> Unit = {},
    ) = write(done, failed) { repository.remove(entry) }

    private fun write(
        done: () -> Unit,
        onFailure: () -> Unit,
        action: suspend () -> Unit,
    ) {
        if (busy) return
        busy = true
        failed = false
        scope.launch {
            try {
                attemptOrNull({
                    action()
                    done()
                }) {
                    failed = true
                    onFailure()
                }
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

/**
 * The favorite and the note of the ayah [key], or of its tafsir [source] (named [sourceTitle] in the note's dialog),
 * as tiles in one row, between what the sheet offers [before] and [after] them.
 */
@Composable
internal fun SavedActions(
    key: AyahKey,
    source: String? = null,
    sourceTitle: String? = null,
    before: ActionTile? = null,
    after: ActionTile? = null,
) {
    // Drawn while they are still being read: the sheet would otherwise open without the row and then grow.
    val marks = rememberSavedMarks(key, source)
    val star = marks?.star
    val note = marks?.note
    var editing by rememberSaveable(key, source) { mutableStateOf(false) }
    ActionTiles(
        listOfNotNull(
            before,
            ActionTile(
                // Filled while the ayah is a favorite, like its marker on the page; outlined while a tap would add it.
                icon = if (star == null) Res.drawable.ic_star_outline else Res.drawable.ic_star,
                label = stringResource(Res.string.saved_favorites),
                description = stringResource(if (star == null) Res.string.saved_star else Res.string.saved_unstar),
                on = star != null,
                onClick = { marks?.toggleStar() },
            ),
            ActionTile(
                icon = if (note == null) Res.drawable.ic_note_outline else Res.drawable.ic_note,
                label = stringResource(Res.string.saved_note),
                description =
                    stringResource(if (note == null) Res.string.saved_add_note else Res.string.saved_edit_note),
                on = note != null,
                onClick = { editing = marks != null },
            ),
            after,
        ),
    )
    if (marks == null) return
    if (marks.edits.failed && !editing) {
        Text(stringResource(Res.string.saved_error), Modifier.padding(horizontal = 20.dp))
    }
    if (editing) NoteDialog(marks, sourceTitle) { editing = false }
}

/**
 * The favorite and the note of an ayah or of one of its tafsirs, among its [entries] as they are now, and the edits
 * that change them.
 */
internal class SavedMarks(
    val key: AyahKey,
    val source: String?,
    entries: List<SavedAyah>,
    val edits: SavedEdits,
) {
    val star = entries.firstOrNull { it.note == null }
    val note = entries.firstOrNull { it.note != null }

    /**
     * Stars or unstars. [failed] is told when that could not be saved, for a control with no room to show
     * [SavedEdits.failed].
     */
    fun toggleStar(failed: () -> Unit = {}) {
        if (star == null) edits.save(key, null, source, failed = failed) else edits.remove(star, failed = failed)
    }
}

/** The [SavedMarks] of the ayah [key] or of its tafsir [source]; `null` until they are read. */
@Composable
internal fun rememberSavedMarks(
    key: AyahKey,
    source: String?,
): SavedMarks? {
    val repository = koinInject<SavedAyahRepository>()
    val edits = rememberSavedEdits(repository)
    val entries by remember(key, source, repository) { repository.forAyah(key, source) }
        .collectAsStateWithLifecycle(null)
    return entries?.let { SavedMarks(key, source, it, edits) }
}

/** Adds, edits or deletes the note of [marks]; the title names their ayah, and their tafsir by its [sourceTitle]. */
@Composable
internal fun NoteDialog(
    marks: SavedMarks,
    sourceTitle: String?,
    dismiss: () -> Unit,
) {
    val key = marks.key
    val source = marks.source
    val entry = marks.note
    val edits = marks.edits
    val draft = key(key, source) { rememberTextFieldState(entry?.note.orEmpty()) }
    var deleting by rememberSaveable(key, source) { mutableStateOf(false) }
    val cancel = {
        when {
            edits.busy -> Unit
            deleting -> deleting = false
            else -> dismiss()
        }
    }
    val ayah = key.arabicReference()
    val reference = if (sourceTitle == null) ayah else stringResource(Res.string.tafsir_mark_heading, sourceTitle, ayah)
    val label = if (entry == null) Res.string.saved_add_note else Res.string.saved_edit_note
    AppDialog(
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
                DeleteNoteButton(enabled = !edits.busy) { edits.remove(entry, done = dismiss) }
            } else {
                TextButton(
                    onClick = { edits.save(key, draft.text.toString(), source, done = dismiss) },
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
