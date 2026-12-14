package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.bookmarks.rememberTimeText
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.ic_remove_circle
import com.haithamassoli.aywabayan.ui.resources.recent_page
import com.haithamassoli.aywabayan.ui.resources.recent_page_title
import com.haithamassoli.aywabayan.ui.resources.recent_pages
import com.haithamassoli.aywabayan.ui.resources.recent_remove
import com.haithamassoli.aywabayan.ui.resources.recent_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** A place read recently (a reading session): read from [startPage] to [page], last at [readAt]. */
@Immutable
internal data class RecentReading(
    val id: Long,
    val startPage: Int,
    val page: Int,
    val readAt: Instant,
    /** The surahs the header of [page] names. */
    val surahs: List<Int>,
    /** The juz of [page]. */
    val juz: Int,
)

/**
 * آخر القراءات at the end of the الفواصل tab: a caption, then one card with a row per place. Tapping a row opens
 * its page; while the tab is edited every row gets a delete control instead. Nothing is drawn without places.
 */
@Composable
internal fun RecentReadingsSection(
    recent: List<RecentReading>,
    editing: Boolean,
    onNavigateToPage: (Int) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (recent.isEmpty()) return
    Text(
        text = stringResource(Res.string.recent_title),
        color = AyWaBayanThemeTokens.colors.secondaryText,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 32.dp, top = 24.dp, end = 32.dp, bottom = 8.dp)
                .semantics { heading() },
    )
    GroupedCard {
        recent.forEach { reading ->
            RecentReadingRow(
                reading = reading,
                onClick = if (editing) null else ({ onNavigateToPage(reading.page) }),
                editing = editing,
                onDelete = { onDelete(reading.id) },
            )
        }
    }
}

/**
 * A row in the style of the bookmark rows: the history icon, the surahs of the page, and the subtitle
 * «٣:١٧ م   من الصفحة ٤٤٨ إلى ٤٥١ - الجزء ٢٣».
 */
@Composable
private fun RecentReadingRow(
    reading: RecentReading,
    onClick: (() -> Unit)?,
    editing: Boolean,
    onDelete: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val title = reading.title()
    val location =
        if (reading.startPage == reading.page) {
            stringResource(
                Res.string.recent_page,
                reading.page.toArabicIndicDigits(),
                reading.juz.toArabicIndicDigits(),
            )
        } else {
            stringResource(
                Res.string.recent_pages,
                reading.startPage.toArabicIndicDigits(),
                reading.page.toArabicIndicDigits(),
                reading.juz.toArabicIndicDigits(),
            )
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 57.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditControl(editing) {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onDelete) {
                Icon(
                    painter = painterResource(Res.drawable.ic_remove_circle),
                    contentDescription = stringResource(Res.string.recent_remove, title),
                    tint = colors.redText,
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        // 24 dp inside the 30 dp of the bookmark icons, so the titles of both cards line up.
        Icon(
            painter = painterResource(Res.drawable.ic_history),
            contentDescription = null,
            tint = colors.tint,
            modifier = Modifier.size(30.dp).padding(3.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = rememberTimeText(reading.readAt),
                    fontSize = 13.sp,
                    color = colors.text,
                    maxLines = 1,
                )
                Text(
                    text = location,
                    fontSize = 13.sp,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** «الأحقاف», or «الإخلاص، الفلق» for a page that names two surahs; «الصفحة ٥» when it names none. */
@Composable
private fun RecentReading.title(): String {
    val names = surahs.mapNotNull(Surahs::get).map { it.nameArabic }
    return if (names.isEmpty()) {
        stringResource(Res.string.recent_page_title, page.toArabicIndicDigits())
    } else {
        names.joinToString("، ")
    }
}
