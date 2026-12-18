package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.ui.bookmarks.fullName
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.rememberCopier
import com.haithamassoli.aywabayan.ui.designsystem.scaledLineHeight
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.bookmark
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_copy
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_star_outline
import com.haithamassoli.aywabayan.ui.resources.saved_add_note
import com.haithamassoli.aywabayan.ui.resources.saved_edit_note
import com.haithamassoli.aywabayan.ui.resources.saved_error
import com.haithamassoli.aywabayan.ui.resources.saved_star
import com.haithamassoli.aywabayan.ui.resources.saved_unstar
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_actions
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_bookmark
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_bookmarked
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_copied
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_copy
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_note
import com.haithamassoli.aywabayan.ui.saved.NoteDialog
import com.haithamassoli.aywabayan.ui.saved.SavedEdits
import com.haithamassoli.aywabayan.ui.saved.SavedMarks
import com.haithamassoli.aywabayan.ui.saved.rememberSavedEdits
import com.haithamassoli.aywabayan.ui.study.TafsirActionsSheet
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The marks of a tafsir as a row of icon buttons, on the tafsir screen where one tafsir shows at a time: its star
 * (filled while it is a favorite, a toggle that morphs as Material 3 Expressive toggles do), its note, the bookmark
 * on it (filled in the bookmark's colour while one marks it; opens the bookmarks to place one) and «نسخ النص».
 */
@Composable
internal fun TafsirMarkButtons(
    target: TafsirTarget,
    marks: SavedMarks?,
    bookmark: Bookmark?,
    modifier: Modifier = Modifier,
) {
    val copy = rememberCopier()
    val copied = stringResource(Res.string.tafsir_mark_copied)
    var editing by rememberSaveable(target.key, target.source) { mutableStateOf(false) }
    var bookmarks by rememberSaveable(target.key, target.source) { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StarToggle(marks)
        MarkButton(
            icon = Res.drawable.ic_note,
            label = stringResource(if (marks?.note == null) Res.string.saved_add_note else Res.string.saved_edit_note),
            tint = if (marks?.note == null) AyWaBayanThemeTokens.colors.tint else AyWaBayanThemeTokens.colors.note.icon,
            enabled = marks != null,
        ) { editing = true }
        BookmarkButton(bookmark) { bookmarks = true }
        MarkButton(Res.drawable.ic_copy, stringResource(Res.string.tafsir_mark_copy)) {
            copy(target.copyText(), copied)
        }
    }
    if (editing && marks != null) {
        NoteDialog(target.key, marks.note, marks.edits, target.source, target.title) { editing = false }
    }
    if (bookmarks) {
        TafsirActionsSheet(
            ayah = target.key,
            source = target.source,
            title = target.title,
            text = target.text,
            onDismiss = { bookmarks = false },
            allBookmarksFirst = true,
        )
    }
}

/**
 * The marks of a tafsir in the tafsir mode, where a card follows every ayah: only what the card holds already (its
 * note and its bookmark, each opening what changes it), the star, and «…» for the rest (the bookmarks, the note and
 * «نسخ النص» in [TafsirActionsSheet]). Four buttons under every card would crowd the page.
 */
@Composable
internal fun RowScope.TafsirCardMarks(
    target: TafsirTarget,
    marks: SavedMarks?,
    bookmark: Bookmark?,
) {
    var editing by rememberSaveable(target.key, target.source) { mutableStateOf(false) }
    var actions by rememberSaveable(target.key, target.source) { mutableStateOf(false) }
    if (bookmark != null) BookmarkButton(bookmark) { actions = true }
    if (marks?.note != null) {
        MarkButton(
            Res.drawable.ic_note,
            stringResource(Res.string.saved_edit_note),
            AyWaBayanThemeTokens.colors.note.icon,
        ) {
            editing = true
        }
    }
    StarToggle(marks)
    MarkButton(Res.drawable.ic_more_horiz, stringResource(Res.string.tafsir_mark_actions, target.title)) {
        actions = true
    }
    if (editing && marks != null) {
        NoteDialog(target.key, marks.note, marks.edits, target.source, target.title) { editing = false }
    }
    if (actions) {
        TafsirActionsSheet(target.key, target.source, target.title, target.text, onDismiss = { actions = false })
    }
}

/**
 * The note of a tafsir under its marks on the tafsir screen, in the note's own colour so it reads as the reader's
 * words and not the book's; a tap edits it. Nothing while the tafsir has no note.
 */
@Composable
internal fun TafsirNote(
    target: TafsirTarget,
    marks: SavedMarks?,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    if (marks == null) return
    val note = marks.note?.note ?: return
    var editing by rememberSaveable(target.key, target.source) { mutableStateOf(false) }
    val colors = AyWaBayanThemeTokens.colors
    val label = stringResource(Res.string.tafsir_mark_note)
    Surface(
        color = colors.note.selection,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .clickable(onClickLabel = stringResource(Res.string.saved_edit_note), role = Role.Button) {
                        editing = true
                    }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = label, fontSize = 13.sp * scale, color = colors.secondaryText)
            Text(
                text = note,
                fontSize = 16.sp * scale,
                lineHeight = scaledLineHeight(scale),
                color = colors.text,
                maxLines = NOTE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (editing) NoteDialog(target.key, marks.note, marks.edits, target.source, target.title) { editing = false }
}

/**
 * The marks of every tafsir on a page of the tafsir mode, read once for the page (a query for their stars and notes,
 * one for the bookmarks) instead of once for each card: a page shows dozens of cards, and the pager composes the
 * pages beside it too.
 */
@Stable
internal class TafsirPageMarks(
    private val saved: Map<Pair<AyahKey, String>, List<SavedAyah>>?,
    private val placed: Map<Pair<AyahKey, String>, Bookmark>,
    private val edits: SavedEdits,
) {
    /** The star and note of the tafsir [source] of [key]; `null` until the page's marks are read. */
    fun saved(
        key: AyahKey,
        source: String,
    ): SavedMarks? {
        val entries = saved?.let { it[key to source].orEmpty() } ?: return null
        return SavedMarks(
            key,
            source,
            entries.firstOrNull { it.note == null },
            entries.firstOrNull { it.note != null },
            edits,
        )
    }

    /** The bookmark placed last on the tafsir [source] of [key]. */
    fun bookmark(
        key: AyahKey,
        source: String,
    ): Bookmark? = placed[key to source]
}

/** The [TafsirPageMarks] of the mushaf [page]. */
@Composable
internal fun rememberTafsirPageMarks(page: Int): TafsirPageMarks {
    val savedRepository = koinInject<SavedAyahRepository>()
    val bookmarkRepository = koinInject<BookmarkRepository>()
    val edits = rememberSavedEdits(savedRepository)
    val saved by remember(savedRepository, page) {
        savedRepository.tafsirMarks(page).map { all -> all.groupBy { it.key to it.source.orEmpty() } }
    }.collectAsStateWithLifecycle(null)
    val placed by remember(bookmarkRepository) {
        bookmarkRepository.bookmarks.map { all ->
            // Placed last wins: associateBy keeps the last of each tafsir.
            all
                .filter { it.placement?.source != null }
                .sortedBy { it.placement!!.placedAt }
                .associateBy { it.placement!!.key to it.placement!!.source!! }
        }
    }.collectAsStateWithLifecycle(emptyMap())
    return remember(saved, placed, edits) { TafsirPageMarks(saved, placed, edits) }
}

/** The bookmark that marks the tafsir [source] of [key], the one placed last; `null` when none does. */
@Composable
internal fun rememberBookmarkOn(
    key: AyahKey,
    source: String,
): Bookmark? {
    val repository = koinInject<BookmarkRepository>()
    val color by remember(repository, key, source) {
        repository.bookmarks.map { all ->
            all
                .filter { it.placement?.let { p -> p.key == key && p.source == source } == true }
                .maxByOrNull { it.placement!!.placedAt }
        }
    }.collectAsStateWithLifecycle(null)
    return color
}

/** The star of a tafsir: outlined, then filled while it is a favorite. Disabled until the favorites are read. */
@Composable
private fun StarToggle(marks: SavedMarks?) {
    val starred = marks?.star != null
    // A lone icon has no room for the error a card shows under its rows: the snackbar says it instead.
    val notices = LocalNotices.current
    val failed = stringResource(Res.string.saved_error)
    IconToggleButton(
        checked = starred,
        onCheckedChange = { marks?.toggleStar { notices?.say(failed) } },
        enabled = marks != null && !marks.edits.busy,
        shapes = IconButtonDefaults.toggleableShapes(),
    ) {
        Icon(
            painter = painterResource(if (starred) Res.drawable.ic_star else Res.drawable.ic_star_outline),
            contentDescription = stringResource(if (starred) Res.string.saved_unstar else Res.string.saved_star),
            tint = if (starred) AyWaBayanThemeTokens.colors.favorite.icon else AyWaBayanThemeTokens.colors.tint,
        )
    }
}

/**
 * The bookmark button: filled in the colour of the [bookmark] on the tafsir and named after it («عليه الفاصل
 * الأزرق»), outlined in the tint while none is.
 */
@Composable
private fun BookmarkButton(
    bookmark: Bookmark?,
    onClick: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    MarkButton(
        icon = if (bookmark == null) Res.drawable.ic_bookmark_outline else Res.drawable.ic_bookmark,
        label =
            if (bookmark == null) {
                stringResource(Res.string.tafsir_mark_bookmark)
            } else {
                stringResource(
                    Res.string.tafsir_mark_bookmarked,
                    bookmark.name ?: stringResource(bookmark.color.fullName),
                )
            },
        tint = bookmark?.let { colors.bookmark(it.color).icon } ?: colors.tint,
        onClick = onClick,
    )
}

@Composable
private fun MarkButton(
    icon: DrawableResource,
    label: String,
    tint: Color = AyWaBayanThemeTokens.colors.tint,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, shapes = IconButtonDefaults.shapes()) {
        Icon(painter = painterResource(icon), contentDescription = label, tint = tint)
    }
}

/** How much of a long note the tafsir screen shows; a tap opens the whole of it. */
private const val NOTE_LINES = 4
