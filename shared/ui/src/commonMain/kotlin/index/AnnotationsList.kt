package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotationRepository
import com.haithamassoli.aywabayan.ui.annotations.AnnotationStatus
import com.haithamassoli.aywabayan.ui.annotations.AnnotationStatusReader
import com.haithamassoli.aywabayan.ui.annotations.EntryKey
import com.haithamassoli.aywabayan.ui.annotations.label
import com.haithamassoli.aywabayan.ui.annotations.rememberAnnotationStatus
import com.haithamassoli.aywabayan.ui.annotations.rememberAnnotationStatusReader
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.BookmarkSwatch
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.designsystem.theme.highlight
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.annotation_benefit_meaning
import com.haithamassoli.aywabayan.ui.resources.annotation_note
import com.haithamassoli.aywabayan.ui.resources.annotation_question_meaning
import com.haithamassoli.aywabayan.ui.resources.annotation_reflection_meaning
import com.haithamassoli.aywabayan.ui.resources.annotation_review_meaning
import com.haithamassoli.aywabayan.ui.resources.annotations_all
import com.haithamassoli.aywabayan.ui.resources.annotations_changed
import com.haithamassoli.aywabayan.ui.resources.annotations_delete
import com.haithamassoli.aywabayan.ui.resources.annotations_empty_body
import com.haithamassoli.aywabayan.ui.resources.annotations_empty_filtered
import com.haithamassoli.aywabayan.ui.resources.annotations_empty_title
import com.haithamassoli.aywabayan.ui.resources.annotations_filter
import com.haithamassoli.aywabayan.ui.resources.annotations_meanings
import com.haithamassoli.aywabayan.ui.resources.annotations_not_installed
import com.haithamassoli.aywabayan.ui.resources.annotations_unreadable
import com.haithamassoli.aywabayan.ui.resources.ic_delete
import com.haithamassoli.aywabayan.ui.resources.ic_highlighter
import com.haithamassoli.aywabayan.ui.resources.ic_info
import com.haithamassoli.aywabayan.ui.resources.ic_note
import com.haithamassoli.aywabayan.ui.resources.saved_error
import com.haithamassoli.aywabayan.ui.study.rememberPassage
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirTitles
import com.haithamassoli.aywabayan.ui.study.tafsir.rememberTafsirTitles
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.math.abs

/**
 * «التظليلات»: the reader's highlights and notes on tafsir passages, the last changed first, filtered by colour. A
 * row opens the tafsir at its ayah and shows the passage there ([onOpenTafsir] with the annotation's id). A passage
 * that is no longer in its tafsir says so («تغيّر النص») and can be deleted here; the others change in the reader.
 */
@Composable
internal fun AnnotationsList(onOpenTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit) {
    val repository = koinInject<TafsirAnnotationRepository>()
    val all by remember(repository) { repository.all() }.collectAsStateWithLifecycle(null)
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val color = AnnotationColor.fromId(filter)
    val titles = rememberTafsirTitles()
    val reader = rememberAnnotationStatusReader()
    val scope = rememberCoroutineScope()
    val notices = LocalNotices.current
    val failed = stringResource(Res.string.saved_error)
    val remove: (TafsirAnnotation) -> Unit = { annotation ->
        scope.launch { attemptOrNull({ repository.remove(annotation.id) }) { notices?.say(failed) } }
    }
    Column(Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.groupedBackground)) {
        val loaded = all
        when {
            loaded == null -> {
                CenteredProgress()
            }

            loaded.isEmpty() -> {
                EmptyAnnotations()
            }

            else -> {
                ColorFilters(color) { filter = it?.id }
                val shown =
                    remember(loaded, color) {
                        if (color ==
                            null
                        ) {
                            loaded
                        } else {
                            loaded.filter { it.color == color }
                        }
                    }
                Box(Modifier.weight(1f).fadesInOn(color)) {
                    if (shown.isEmpty()) {
                        IndexMessage(stringResource(Res.string.annotations_empty_filtered))
                    } else {
                        AnnotationRows(shown, loaded, titles, reader, onOpenTafsir, remove)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorFilters(
    selected: AnnotationColor?,
    onSelect: (AnnotationColor?) -> Unit,
) {
    val label = stringResource(Res.string.annotations_filter)
    LazyRow(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }.selectableGroup(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(
            key = "all",
        ) { Filter(stringResource(Res.string.annotations_all), null, selected == null) { onSelect(null) } }
        items(AnnotationColor.entries, key = { it.id }) { color ->
            Filter(stringResource(color.label), color, selected == color) { onSelect(color) }
        }
    }
}

@Composable
private fun Filter(
    label: String,
    color: AnnotationColor?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = color?.let { { Dot(colors.highlight(it).icon, 12.dp) } },
        shapes = FilterChipDefaults.shapes(),
        modifier = Modifier.semantics { role = Role.RadioButton },
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = colors.groupedBackground,
                labelColor = colors.text,
                selectedContainerColor = colors.tintHighlight,
                selectedLabelColor = colors.tint,
            ),
        border =
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = colors.groupedAccessory,
            ),
    )
}

@Composable
private fun Dot(
    color: androidx.compose.ui.graphics.Color,
    size: Dp,
) {
    Box(Modifier.size(size).background(color, CircleShape))
}

@Composable
private fun AnnotationRows(
    annotations: List<TafsirAnnotation>,
    all: List<TafsirAnnotation>,
    titles: TafsirTitles,
    reader: AnnotationStatusReader,
    onOpenTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
    remove: (TafsirAnnotation) -> Unit,
) {
    // A row's status depends on the other annotations of its entry, filtered out or not: one may hide it.
    val byEntry = remember(all) { all.groupBy { EntryKey(it.key, it.source) } }
    LazyColumn(
        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(annotations, key = { it.id }) { annotation ->
            // Looked up for the rows on screen only, as they come into view.
            val siblings = byEntry[EntryKey(annotation.key, annotation.source)] ?: listOf(annotation)
            val status = rememberAnnotationStatus(reader, annotation, siblings)
            AnnotationRow(
                annotation = annotation,
                title = titles.of(annotation.source).orEmpty(),
                status = status,
                open = { onOpenTafsir(annotation.page, annotation.key, annotation.source, annotation.id) },
                remove = { remove(annotation) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun AnnotationRow(
    annotation: TafsirAnnotation,
    title: String,
    status: AnnotationStatus,
    open: () -> Unit,
    remove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val swatch = annotation.color?.let { colors.highlight(it) }
    val changed = status == AnnotationStatus.Changed
    Row(
        modifier =
            modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .clip(RowShape)
                .background(colors.secondaryGroupedBackground)
                .clickable(onClick = open)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RowHeader(annotation, swatch, status)
            TintedQuote(
                quote = annotation.passage.quote,
                tint = swatch?.selection.takeUnless { changed },
                color = if (changed) colors.secondaryText else colors.text,
            )
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.tint)
            annotation.note?.let { RowNote(it) }
        }
        if (changed) {
            IconButton(
                onClick = remove,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.padding(start = 4.dp),
            ) {
                Icon(
                    painterResource(Res.drawable.ic_delete),
                    stringResource(Res.string.annotations_delete),
                    tint = colors.redText,
                )
            }
        }
    }
}

/**
 * The passage of a row, on its colour's tint: one rounded box behind each line, as in the tafsir. A background on the
 * text's span would leave a seam between the words on iOS, which draws it word by word.
 */
@Composable
private fun TintedQuote(
    quote: String,
    tint: androidx.compose.ui.graphics.Color?,
    color: androidx.compose.ui.graphics.Color,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = rememberPassage(quote),
        fontSize = 17.sp,
        lineHeight = 30.sp,
        color = color,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it },
        modifier =
            Modifier.drawBehind {
                val fill = tint ?: return@drawBehind
                val lines = layout ?: return@drawBehind
                val corner = CornerRadius(4.dp.toPx())
                // A little apart, so that each line reads as its own box.
                val gap = 2.dp.toPx()
                for (line in 0 until lines.lineCount) {
                    // A line cut with «…» fills the width, and its bounds do not count the ellipsis.
                    val cut = lines.isLineEllipsized(line)
                    val left = if (cut) 0f else lines.getLineLeft(line)
                    val right = if (cut) size.width else lines.getLineRight(line)
                    drawRoundRect(
                        color = fill,
                        topLeft = Offset(minOf(left, right), lines.getLineTop(line) + gap),
                        size = Size(abs(right - left), lines.getLineBottom(line) - lines.getLineTop(line) - 2 * gap),
                        cornerRadius = corner,
                    )
                }
            },
    )
}

/** The colour (or the note icon), the status and the ayah of a row. */
@Composable
private fun RowHeader(
    annotation: TafsirAnnotation,
    swatch: BookmarkSwatch?,
    status: AnnotationStatus,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (swatch != null) {
            Dot(swatch.icon, 10.dp)
        } else {
            Icon(painterResource(Res.drawable.ic_note), null, Modifier.size(16.dp), tint = colors.note.icon)
        }
        Text(
            text = stringResource(annotation.color?.label ?: Res.string.annotation_note),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.text,
        )
        when (status) {
            AnnotationStatus.Changed -> Badge(Res.string.annotations_changed)
            AnnotationStatus.NotInstalled -> Badge(Res.string.annotations_not_installed)
            AnnotationStatus.Unreadable -> Badge(Res.string.annotations_unreadable)
            else -> Unit
        }
        Spacer(Modifier.weight(1f))
        Text(annotation.key.arabicReference(), fontSize = 13.sp, color = colors.secondaryText)
    }
}

/** The note of a row, under a rule. */
@Composable
private fun RowNote(note: String) {
    val colors = AyWaBayanThemeTokens.colors
    // The same gap as the row's column it is in.
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.selection))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                painterResource(Res.drawable.ic_note),
                null,
                Modifier.padding(top = 3.dp).size(16.dp),
                tint = colors.note.icon,
            )
            Text(note, fontSize = 14.sp, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Badge(text: StringResource) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier
            .background(
                colors.tertiaryBackground,
                RoundedCornerShape(8.dp),
            ).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(Res.drawable.ic_info), null, Modifier.size(12.dp), tint = colors.secondaryText)
        Text(stringResource(text), fontSize = 12.sp, color = colors.secondaryText)
    }
}

/** No annotation yet: how to make one, and what the four colours mean. */
@Composable
private fun EmptyAnnotations() {
    val colors = AyWaBayanThemeTokens.colors
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.size(96.dp).background(colors.tintHighlight, RoundedCornerShape(32.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(Res.drawable.ic_highlighter), null, Modifier.size(44.dp), tint = colors.tint)
        }
        Text(
            stringResource(Res.string.annotations_empty_title),
            fontSize = 19.sp,
            style = LocalTextStyle.current.asHeading(),
            fontWeight = FontWeight.SemiBold,
            color = colors.text,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(Res.string.annotations_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.fillMaxWidth().background(colors.secondaryGroupedBackground, RowShape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(Res.string.annotations_meanings),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.secondaryText,
            )
            AnnotationColor.entries.forEach { color ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Dot(colors.highlight(color).icon, 12.dp)
                    Text(
                        stringResource(color.label),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text,
                    )
                    Text(stringResource(color.meaning), fontSize = 14.sp, color = colors.secondaryText)
                }
            }
        }
    }
}

private val AnnotationColor.meaning: StringResource
    get() =
        when (this) {
            AnnotationColor.Benefit -> Res.string.annotation_benefit_meaning
            AnnotationColor.Reflection -> Res.string.annotation_reflection_meaning
            AnnotationColor.Question -> Res.string.annotation_question_meaning
            AnnotationColor.Review -> Res.string.annotation_review_meaning
        }

private val RowShape = RoundedCornerShape(16.dp)
