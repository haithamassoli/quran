package com.haithamassoli.aywabayan.ui.index

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkActionRow
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkDialog
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkRow
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkSlot
import com.haithamassoli.aywabayan.ui.bookmarks.fullTitle
import com.haithamassoli.aywabayan.ui.bookmarks.title
import com.haithamassoli.aywabayan.ui.bookmarks.unusedColor
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_edit
import com.haithamassoli.aywabayan.ui.resources.bookmark_new
import com.haithamassoli.aywabayan.ui.resources.bookmark_remove
import com.haithamassoli.aywabayan.ui.resources.bookmarks_done
import com.haithamassoli.aywabayan.ui.resources.bookmarks_edit
import com.haithamassoli.aywabayan.ui.resources.bookmarks_empty
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_info
import com.haithamassoli.aywabayan.ui.resources.ic_remove_circle
import com.haithamassoli.aywabayan.ui.resources.index_load_failed
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The الفواصل tab, in the Ayah app's grouped style: the title, «تحرير», then one card with every bookmark. A placed
 * bookmark shows when and where it was placed, and tapping it opens its page, or the tafsir it marks; an unplaced one
 * is listed with an outlined icon and does nothing.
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
    onOpenTafsir: (page: Int, ayah: AyahKey, source: String) -> Unit,
    onDelete: (Long) -> Unit,
    onSave: (id: Long?, name: String, color: BookmarkColor) -> Unit,
    onDeleteRecent: (Long) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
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
                .verticalScroll(rememberScrollState()),
    ) {
        when {
            state == IndexUiState.Failed -> {
                IndexMessage(stringResource(Res.string.index_load_failed))
            }

            bookmarks == null -> {
                CenteredProgress()
            }

            else -> {
                TextButton(
                    onClick = { editing = !editing },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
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
                                onOpenTafsir = onOpenTafsir,
                                onDelete = { onDelete(slot.id) },
                                onEdit = { dialogFor = slot.id },
                            )
                        }
                        Unfolding(editing) {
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
    onOpenTafsir: (page: Int, ayah: AyahKey, source: String) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val placed = slot.placed
    val page = placed?.page
    val fullTitle = slot.fullTitle()
    BookmarkRow(
        slot = slot,
        title = slot.title(),
        // A bookmark on a tafsir opens that tafsir, on the page of its ayah.
        onClick =
            when {
                editing || page == null -> null
                placed.source != null -> ({ onOpenTafsir(page, placed.key, placed.source) })
                else -> ({ onNavigateToPage(page) })
            },
        leading = {
            DeleteControl(editing, Res.string.bookmark_remove, fullTitle, onDelete)
        },
        trailing = {
            EditControl(editing) {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onEdit) {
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

/** The delete control «تحرير» brings before a row, which [label] names after the row's [title]. */
@Composable
internal fun RowScope.DeleteControl(
    editing: Boolean,
    label: StringResource,
    title: String,
    onDelete: () -> Unit,
) {
    EditControl(editing) {
        IconButton(shapes = IconButtonDefaults.shapes(), onClick = onDelete) {
            Icon(
                painter = painterResource(Res.drawable.ic_remove_circle),
                contentDescription = stringResource(label, title),
                tint = AyWaBayanThemeTokens.colors.redText,
            )
        }
        Spacer(Modifier.width(4.dp))
    }
}

/** A control that «تحرير» brings into a row: the title moves aside for it, and back. */
@Composable
private fun RowScope.EditControl(
    editing: Boolean,
    content: @Composable () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = editing,
        enter = expandHorizontally(motion.defaultEffectsSpec()) + fadeIn(motion.slowEffectsSpec()),
        exit = shrinkHorizontally(motion.defaultEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

/** [BookmarksTabContent]'s dialog key for «فاصل جديد…»; real ids start at 1. */
private const val NEW_BOOKMARK = 0L
