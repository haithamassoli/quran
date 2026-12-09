package io.github.haithamassoli44.quran.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkActionRow
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkDialog
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkRow
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkSlot
import io.github.haithamassoli44.quran.ui.bookmarks.fullTitle
import io.github.haithamassoli44.quran.ui.bookmarks.title
import io.github.haithamassoli44.quran.ui.bookmarks.unusedColor
import io.github.haithamassoli44.quran.ui.designsystem.components.GroupedCard
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.bookmark_edit
import io.github.haithamassoli44.quran.ui.resources.bookmark_new
import io.github.haithamassoli44.quran.ui.resources.bookmark_remove
import io.github.haithamassoli44.quran.ui.resources.bookmarks_done
import io.github.haithamassoli44.quran.ui.resources.bookmarks_edit
import io.github.haithamassoli44.quran.ui.resources.bookmarks_empty
import io.github.haithamassoli44.quran.ui.resources.bookmarks_title
import io.github.haithamassoli44.quran.ui.resources.ic_add
import io.github.haithamassoli44.quran.ui.resources.ic_info
import io.github.haithamassoli44.quran.ui.resources.ic_remove_circle
import io.github.haithamassoli44.quran.ui.resources.index_load_failed
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The الفواصل tab, in the Ayah app's grouped style: the title, «تحرير», then one card with every bookmark. A placed
 * bookmark shows when and where it was placed, and tapping it opens its page; an unplaced one is listed with an
 * outlined icon and does nothing.
 *
 * While editing («تحرير» → «تم») every bookmark gets a delete control and an ⓘ that opens [BookmarkDialog] to
 * rename or recolour it, and the card ends with «فاصل جديد…».
 *
 * آخر القراءات follows ([RecentReadingsSection]): the last places read, which editing lets the reader delete.
 */
@Composable
internal fun BookmarksTabContent(
    state: IndexUiState,
    onNavigateToPage: (Int) -> Unit,
    onDelete: (Long) -> Unit,
    onSave: (id: Long?, name: String, color: BookmarkColor) -> Unit,
    onDeleteRecent: (Long) -> Unit,
) {
    val colors = QuranThemeTokens.colors
    val bookmarks = (state as? IndexUiState.Ready)?.bookmarks
    val recent = (state as? IndexUiState.Ready)?.recent
    var editing by rememberSaveable { mutableStateOf(false) }
    // The bookmark the dialog edits, or NEW_BOOKMARK; null while it is closed.
    var dialogFor by rememberSaveable { mutableStateOf<Long?>(null) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(colors.groupedBackground)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding(),
    ) {
        DrawerTitle(stringResource(Res.string.bookmarks_title))
        when {
            state == IndexUiState.Failed -> {
                IndexMessage(stringResource(Res.string.index_load_failed))
            }

            bookmarks == null -> {
                CenteredProgress()
            }

            else -> {
                TextButton(onClick = { editing = !editing }, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = stringResource(if (editing) Res.string.bookmarks_done else Res.string.bookmarks_edit),
                        color = colors.tint,
                        fontSize = 15.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (bookmarks.isNotEmpty() || editing) {
                    GroupedCard {
                        bookmarks.forEach { slot ->
                            BookmarkListRow(
                                slot = slot,
                                editing = editing,
                                onNavigateToPage = onNavigateToPage,
                                onDelete = { onDelete(slot.id) },
                                onEdit = { dialogFor = slot.id },
                            )
                        }
                        if (editing) {
                            BookmarkActionRow(
                                title = stringResource(Res.string.bookmark_new),
                                onClick = { dialogFor = NEW_BOOKMARK },
                                icon = Res.drawable.ic_add,
                            )
                        }
                    }
                }
                if (!editing && bookmarks.none { it.placed != null }) {
                    IndexMessage(stringResource(Res.string.bookmarks_empty))
                }
                if (recent != null) {
                    RecentReadingsSection(recent, editing, onNavigateToPage, onDeleteRecent)
                    Spacer(Modifier.height(24.dp))
                }

                val target = dialogFor
                if (target != null) {
                    val slot = bookmarks.firstOrNull { it.id == target }
                    // Shown unless the bookmark is gone; ids are never reused, so a stale key opens nothing.
                    if (target == NEW_BOOKMARK || slot != null) {
                        BookmarkDialog(
                            slot = slot,
                            newColor = bookmarks.unusedColor(),
                            onSave = { name, color ->
                                onSave(slot?.id, name, color)
                                dialogFor = null
                            },
                            onDismiss = { dialogFor = null },
                        )
                    }
                }
            }
        }
    }
}

/** A bookmark of the tab; while [editing], with the delete control before it and ⓘ after it. */
@Composable
private fun BookmarkListRow(
    slot: BookmarkSlot,
    editing: Boolean,
    onNavigateToPage: (Int) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    val page = slot.placed?.page
    val fullTitle = slot.fullTitle()
    BookmarkRow(
        slot = slot,
        title = slot.title(),
        onClick = if (editing || page == null) null else ({ onNavigateToPage(page) }),
        leading = {
            if (editing) {
                IconButton(onClick = onDelete) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_remove_circle),
                        contentDescription = stringResource(Res.string.bookmark_remove, fullTitle),
                        tint = colors.redText,
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
        },
        trailing = {
            if (editing) {
                IconButton(onClick = onEdit) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_info),
                        contentDescription = stringResource(Res.string.bookmark_edit, fullTitle),
                        tint = colors.tint,
                    )
                }
            }
        },
    )
}

/** [BookmarksTabContent]'s dialog key for «فاصل جديد…»; real ids start at 1. */
private const val NEW_BOOKMARK = 0L
