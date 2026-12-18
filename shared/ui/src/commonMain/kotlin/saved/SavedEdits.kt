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
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_heading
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
                action()
                done()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
                onFailure()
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
 * as the rows of a card: the star and «إضافة ملاحظة» / «تعديل الملاحظة».
 */
@Composable
internal fun SavedActions(
    key: AyahKey,
    source: String? = null,
    sourceTitle: String? = null,
) {
    val marks = rememberSavedMarks(key, source) ?: return
    var editing by rememberSaveable(key, source) { mutableStateOf(false) }
    GroupedCard {
        CardRow(
            // Filled while the ayah is a favorite, like its marker on the page; outlined while the row would add it.
            icon = painterResource(if (marks.star == null) Res.drawable.ic_star_outline else Res.drawable.ic_star),
            title = stringResource(if (marks.star == null) Res.string.saved_star else Res.string.saved_unstar),
            onClick = { marks.toggleStar() },
        )
        CardDivider()
        CardRow(
            icon = painterResource(Res.drawable.ic_note),
            title = stringResource(if (marks.note == null) Res.string.saved_add_note else Res.string.saved_edit_note),
            onClick = { editing = true },
        )
        if (marks.edits.failed && !editing) Text(stringResource(Res.string.saved_error))
    }
    if (editing) NoteDialog(key, marks.note, marks.edits, source, sourceTitle) { editing = false }
}

/** The favorite and the note of an ayah or of one of its tafsirs, as they are now, and the edits that change them. */
internal class SavedMarks(
    val key: AyahKey,
    val source: String?,
    val star: SavedAyah?,
    val note: SavedAyah?,
    val edits: SavedEdits,
) {
    /**
     * Stars or unstars. [failed] is told when that could not be saved, for a control with no room to show
     * [SavedEdits.failed].
     */
    fun toggleStar(failed: () -> Unit = {}) {
        if (star == null) edits.save(key, null, source, failed) else edits.remove(star, failed)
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
    val loaded = entries ?: return null
    return SavedMarks(
        key,
        source,
        loaded.firstOrNull { it.note == null },
        loaded.firstOrNull { it.note != null },
        edits,
    )
}

/**
 * Adds, edits or deletes the note of the ayah [key], or of its tafsir [source], which the title names after the ayah
 * ([sourceTitle]).
 */
@Composable
internal fun NoteDialog(
    key: AyahKey,
    entry: SavedAyah?,
    edits: SavedEdits,
    source: String? = null,
    sourceTitle: String? = null,
    dismiss: () -> Unit,
) {
    val draft = key(key, source) { rememberTextFieldState(entry?.note.orEmpty()) }
    var deleting by rememberSaveable(key, source) { mutableStateOf(false) }
    val cancel = {
        when {
            edits.busy -> Unit
            deleting -> deleting = false
            else -> dismiss()
        }
    }
    val reference =
        if (sourceTitle == null) {
            key.arabicReference()
        } else {
            stringResource(Res.string.tafsir_mark_heading, sourceTitle, key.arabicReference())
        }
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
                    onClick = { edits.save(key, draft.text.toString(), source, dismiss) },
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
