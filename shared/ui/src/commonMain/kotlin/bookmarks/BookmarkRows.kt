package io.github.haithamassoli44.quran.ui.bookmarks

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.ui.designsystem.components.isArabicUi
import io.github.haithamassoli44.quran.ui.designsystem.components.localizedNumber
import io.github.haithamassoli44.quran.ui.designsystem.components.reference
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.designsystem.theme.bookmark
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.bookmark_color_blue
import io.github.haithamassoli44.quran.ui.resources.bookmark_color_green
import io.github.haithamassoli44.quran.ui.resources.bookmark_color_orange
import io.github.haithamassoli44.quran.ui.resources.bookmark_color_purple
import io.github.haithamassoli44.quran.ui.resources.bookmark_color_red
import io.github.haithamassoli44.quran.ui.resources.bookmark_color_yellow
import io.github.haithamassoli44.quran.ui.resources.bookmark_location
import io.github.haithamassoli44.quran.ui.resources.bookmark_name_blue
import io.github.haithamassoli44.quran.ui.resources.bookmark_name_green
import io.github.haithamassoli44.quran.ui.resources.bookmark_name_orange
import io.github.haithamassoli44.quran.ui.resources.bookmark_name_purple
import io.github.haithamassoli44.quran.ui.resources.bookmark_name_red
import io.github.haithamassoli44.quran.ui.resources.bookmark_name_yellow
import io.github.haithamassoli44.quran.ui.resources.bookmark_time_am
import io.github.haithamassoli44.quran.ui.resources.bookmark_time_pm
import io.github.haithamassoli44.quran.ui.resources.ic_bookmark
import io.github.haithamassoli44.quran.ui.resources.ic_bookmark_outline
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
 * outlined when not), the [title], and for a placed bookmark the subtitle «٣:١٧ م   البقرة: ٦٦ - الصفحة ١٠».
 *
 * @param onClick `null` makes the row inert (an empty colour in the drawer, which has nowhere to go).
 * @param leading drawn before the icon, e.g. the delete control while the list is edited.
 * @param trailing drawn at the end, e.g. the edit control while the list is edited.
 */
@Composable
internal fun BookmarkRow(
    slot: BookmarkSlot,
    title: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    leading: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = QuranThemeTokens.colors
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
            if (placed != null) BookmarkSubtitle(placed)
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
            tint = QuranThemeTokens.colors.tint,
            modifier = Modifier.size(30.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = QuranThemeTokens.colors.text)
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
    val colors = QuranThemeTokens.colors
    val arabic = isArabicUi()
    val time = rememberTimeText(placed.placedAt, arabic)
    val reference = placed.key.reference(arabic)
    val location =
        if (placed.page == null) {
            reference
        } else {
            stringResource(Res.string.bookmark_location, reference, localizedNumber(placed.page))
        }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = time, fontSize = 13.sp, color = colors.text, maxLines = 1)
        Text(text = location, fontSize = 13.sp, color = colors.secondaryText, maxLines = 1)
    }
}

/**
 * [formatPlacedAt] of [at] in the current language, refreshed every minute so «today» turns into a date at
 * midnight. The rows of آخر القراءات write their times the same way.
 */
@Composable
internal fun rememberTimeText(
    at: Instant,
    arabic: Boolean,
): String {
    var now by remember { mutableStateOf(Clock.System.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1.minutes)
            now = Clock.System.now()
        }
    }
    val am = stringResource(Res.string.bookmark_time_am)
    val pm = stringResource(Res.string.bookmark_time_pm)
    return remember(at, now, arabic, am, pm) {
        formatPlacedAt(at, now, TimeZone.currentSystemDefault(), arabic, am, pm)
    }
}
