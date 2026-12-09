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
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkRow
import io.github.haithamassoli44.quran.ui.bookmarks.fullName
import io.github.haithamassoli44.quran.ui.bookmarks.label
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.bookmark_remove
import io.github.haithamassoli44.quran.ui.resources.bookmarks_done
import io.github.haithamassoli44.quran.ui.resources.bookmarks_edit
import io.github.haithamassoli44.quran.ui.resources.bookmarks_empty
import io.github.haithamassoli44.quran.ui.resources.bookmarks_title
import io.github.haithamassoli44.quran.ui.resources.ic_remove_circle
import io.github.haithamassoli44.quran.ui.resources.index_load_failed
import io.github.haithamassoli44.quran.ui.study.GroupedCard
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The الفواصل tab, in the Ayah app's grouped style: the title, «تحرير», then one card with every bookmark colour.
 * A placed colour shows when and where it was placed, and tapping it opens its page; an empty colour is listed
 * with an outlined icon and does nothing. While editing («تحرير» → «تم»), a placed colour gets a remove control.
 */
@Composable
internal fun BookmarksTabContent(
    state: IndexUiState,
    onNavigateToPage: (Int) -> Unit,
    onRemove: (BookmarkColor) -> Unit,
) {
    val colors = QuranThemeTokens.colors
    val bookmarks = (state as? IndexUiState.Ready)?.bookmarks
    var editMode by rememberSaveable { mutableStateOf(false) }
    val anyPlaced = bookmarks?.any { it.placed != null } == true
    // Nothing is left to edit once every bookmark is removed.
    val editing = editMode && anyPlaced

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
                TextButton(
                    onClick = { editMode = !editing },
                    enabled = anyPlaced,
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = stringResource(if (editing) Res.string.bookmarks_done else Res.string.bookmarks_edit),
                        color = if (anyPlaced) colors.tint else colors.tertiaryText,
                        fontSize = 15.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                GroupedCard {
                    bookmarks.forEach { slot ->
                        val placed = slot.placed
                        BookmarkRow(
                            slot = slot,
                            title = stringResource(slot.color.label),
                            onClick =
                                when {
                                    editing || placed?.page == null -> null
                                    else -> ({ onNavigateToPage(placed.page) })
                                },
                            leading = {
                                if (editing && placed != null) {
                                    val name = stringResource(slot.color.fullName)
                                    IconButton(onClick = { onRemove(slot.color) }) {
                                        Icon(
                                            painter = painterResource(Res.drawable.ic_remove_circle),
                                            contentDescription = stringResource(Res.string.bookmark_remove, name),
                                            tint = colors.redText,
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                } else if (editing) {
                                    // Keeps the icons of all rows in one column while some have the control.
                                    Spacer(Modifier.width(52.dp))
                                }
                            },
                        )
                    }
                }
                if (!anyPlaced) IndexMessage(stringResource(Res.string.bookmarks_empty))
            }
        }
    }
}
