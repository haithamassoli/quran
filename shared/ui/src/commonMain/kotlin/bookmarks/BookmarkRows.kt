package com.haithamassoli.aywabayan.ui.bookmarks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.bookmark
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_blue
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_green
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_orange
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_purple
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_red
import com.haithamassoli.aywabayan.ui.resources.bookmark_color_yellow
import com.haithamassoli.aywabayan.ui.resources.bookmark_location
import com.haithamassoli.aywabayan.ui.resources.bookmark_name_blue
import com.haithamassoli.aywabayan.ui.resources.bookmark_name_green
import com.haithamassoli.aywabayan.ui.resources.bookmark_name_orange
import com.haithamassoli.aywabayan.ui.resources.bookmark_name_purple
import com.haithamassoli.aywabayan.ui.resources.bookmark_name_red
import com.haithamassoli.aywabayan.ui.resources.bookmark_name_yellow
import com.haithamassoli.aywabayan.ui.resources.bookmark_now_at
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_am
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_pm
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.study.tafsir.rememberTafsirTitles
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** «الأحمر»: the colour alone, as the rows of a list of every bookmark name it. */
internal val BookmarkColor.label: StringResource
    get() =
        when (this) {
            BookmarkColor.RED -> Res.string.bookmark_color_red
            BookmarkColor.YELLOW -> Res.string.bookmark_color_yellow
            BookmarkColor.GREEN -> Res.string.bookmark_color_green
            BookmarkColor.BLUE -> Res.string.bookmark_color_blue
            BookmarkColor.ORANGE -> Res.string.bookmark_color_orange
            BookmarkColor.PURPLE -> Res.string.bookmark_color_purple
        }

/** «الفاصل الأحمر»: the full name, for a row on its own and for accessibility. */
internal val BookmarkColor.fullName: StringResource
    get() =
        when (this) {
            BookmarkColor.RED -> Res.string.bookmark_name_red
            BookmarkColor.YELLOW -> Res.string.bookmark_name_yellow
            BookmarkColor.GREEN -> Res.string.bookmark_name_green
            BookmarkColor.BLUE -> Res.string.bookmark_name_blue
            BookmarkColor.ORANGE -> Res.string.bookmark_name_orange
            BookmarkColor.PURPLE -> Res.string.bookmark_name_purple
        }

/** The row title of a bookmark in a list of them: its name, or its colour («الأحمر»). */
@Composable
internal fun BookmarkSlot.title(): String = name ?: stringResource(color.label)

/** The title of a bookmark on its own: its name, or the full name of its colour («الفاصل الأحمر»). */
@Composable
internal fun BookmarkSlot.fullTitle(): String = name ?: stringResource(color.fullName)

/**
 * A row of Ayah's bookmark cards: the bookmark icon in the colour (filled when the colour marks an ayah,
 * outlined when not), the [title], and for a placed bookmark the subtitle «٣:١٧ م   البقرة: ٦٦ - الصفحة ١٠», and the
 * name of the tafsir under it when the bookmark marks one.
 *
 * @param onClick `null` makes the row inert (an empty colour in the drawer, which has nowhere to go).
 * @param leading drawn before the icon, e.g. the delete control while the list is edited.
 * @param trailing drawn at the end, e.g. the edit control while the list is edited.
 * @param subtitle what stands under the title of a placed bookmark.
 */
@Composable
internal fun BookmarkRow(
    slot: BookmarkSlot,
    title: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    leading: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
    subtitle: @Composable (PlacedBookmark) -> Unit = { BookmarkSubtitle(it) },
) {
    val colors = AyWaBayanThemeTokens.colors
    val placed = slot.placed
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 57.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        BookmarkIcon(filled = placed != null, tint = colors.bookmark(slot.color).icon)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
            if (placed != null) subtitle(placed)
        }
        trailing()
    }
}

/**
 * A row that leads to bookmarks rather than being one, such as «فاصل آخر…» (an outlined bookmark) or
 * «فاصل جديد…» (a plus), with the [icon] in the tint.
 */
@Composable
internal fun BookmarkActionRow(
    title: String,
    onClick: () -> Unit,
    icon: DrawableResource = Res.drawable.ic_bookmark_outline,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = 57.dp)
                .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = AyWaBayanThemeTokens.colors.tint,
            modifier = Modifier.size(30.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = AyWaBayanThemeTokens.colors.text)
    }
}

/**
 * The bookmark icon of Ayah's rows: filled for a placed bookmark, outlined for an unplaced one. 30 dp unless
 * [modifier] sets a size (the first size modifier wins).
 */
@Composable
internal fun BookmarkIcon(
    filled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Icon(
        painter = painterResource(if (filled) Res.drawable.ic_bookmark else Res.drawable.ic_bookmark_outline),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(30.dp),
    )
}

@Composable
private fun BookmarkSubtitle(placed: PlacedBookmark) {
    val colors = AyWaBayanThemeTokens.colors
    val time = rememberTimeText(placed.placedAt)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = time, fontSize = 13.sp, color = colors.text, maxLines = 1)
            Text(text = placed.location(), fontSize = 13.sp, color = colors.secondaryText, maxLines = 1)
        }
        MarkedTafsir(placed)
    }
}

/** «الآن: البقرة: ٦٦ - الصفحة ١٠», and the tafsir it marks: the place a tap would take the bookmark from. */
@Composable
internal fun BookmarkPlace(placed: PlacedBookmark) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(Res.string.bookmark_now_at, placed.location()),
            fontSize = 13.sp,
            color = AyWaBayanThemeTokens.colors.secondaryText,
        )
        MarkedTafsir(placed)
    }
}

/** «البقرة: ٦٦ - الصفحة ١٠», without the page when it cannot be read. */
@Composable
private fun PlacedBookmark.location(): String {
    val reference = key.arabicReference()
    return page?.let { stringResource(Res.string.bookmark_location, reference, it.toArabicIndicDigits()) } ?: reference
}

/** A bookmark on a tafsir names it, on a line of its own: a book's name can be long. */
@Composable
private fun MarkedTafsir(placed: PlacedBookmark) {
    val title = placed.source?.let { rememberTafsirTitles().of(it) } ?: return
    Text(
        text = title,
        fontSize = 13.sp,
        color = AyWaBayanThemeTokens.colors.tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * [formatPlacedAt] of [at], refreshed every minute so «today» turns into a date at midnight. The rows of
 * آخر القراءات write their times the same way.
 */
@Composable
internal fun rememberTimeText(at: Instant): String {
    var now by remember { mutableStateOf(Clock.System.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1.minutes)
            now = Clock.System.now()
        }
    }
    val am = stringResource(Res.string.bookmark_time_am)
    val pm = stringResource(Res.string.bookmark_time_pm)
    return remember(at, now, am, pm) {
        formatPlacedAt(at, now, TimeZone.currentSystemDefault(), am, pm)
    }
}
