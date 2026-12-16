package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.aboveContent
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_drag_handle
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_hidden_chosen
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_hidden_other
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_more
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_move_down
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_move_up
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_none
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_others
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_quran_text_hint
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_section
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_selected
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_selected_hint
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_title
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_quran_text
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_quran_text_subtitle
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The tafsir picker: the Quran text alone first, as in the Ayah app's book list, then the chosen tafsirs, in the
 * order the tafsir mode shows them under each ayah, each with a handle to drag it to another place, then the
 * other tafsirs to add. Ticking or unticking a row adds or removes it at once; there is nothing to confirm. While
 * the Quran text is ticked, the tafsirs stay listed as the reader left them, dimmed, and a tap on one brings them
 * back. [onOpenManager] opens the download management screen, for books that
 * are not on the device yet.
 *
 * @param onReorder the order of the chosen tafsirs a drag left, when it ends.
 */
@Composable
internal fun TafsirPickerContent(
    state: TafsirChoices?,
    onToggle: (String) -> Unit,
    onToggleQuranText: () -> Unit,
    onReorder: (List<String>) -> Unit,
    onMoveBy: (id: String, offset: Int) -> Unit,
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Scaffold(
        modifier = modifier,
        containerColor = colors.groupedBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(Res.string.study_tafsir_picker_title),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = colors.text,
                    )
                },
                navigationIcon = {
                    CompositionLocalProvider(LocalContentColor provides colors.tint) { BackButton(onClick = onBack) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.quranBars),
            )
        },
    ) { padding ->
        if (state == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                LoadingIndicator(color = colors.tint)
            }
        } else {
            PickerList(state, onToggle, onToggleQuranText, onReorder, onMoveBy, onOpenManager, padding)
        }
    }
}

@Composable
private fun PickerList(
    state: TafsirChoices,
    onToggle: (String) -> Unit,
    onToggleQuranText: () -> Unit,
    onReorder: (List<String>) -> Unit,
    onMoveBy: (id: String, offset: Int) -> Unit,
    onOpenManager: () -> Unit,
    padding: PaddingValues,
) {
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    // The order under the finger. The library needs each move in the list before onMove returns, which a round
    // trip through the view model's flows cannot promise; the order goes to the view model when the drag ends.
    var dragOrder by remember { mutableStateOf<List<TafsirSource>?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val selected = dragOrder?.takeIf { it.toSet() == state.selected.toSet() } ?: state.selected
    // The view model has the order (or a newer change): its list is the one to show again.
    LaunchedEffect(state.selected) { if (!dragging) dragOrder = null }
    val reorderState =
        rememberReorderableLazyListState(listState) { from, to ->
            val current = dragOrder ?: selected
            val fromIndex = current.indexOfFirst { it.id == from.key }
            val toIndex = current.indexOfFirst { it.id == to.key }
            if (fromIndex >= 0 && toIndex >= 0) {
                dragOrder = current.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = padding.aboveContent(bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        quranTextItems(checked = state.quranTextOnly, onToggle = onToggleQuranText)
        selectedItems(
            selected = selected,
            dimmed = state.quranTextOnly,
            reorderState = reorderState,
            onToggle = onToggle,
            onMoveBy = onMoveBy,
            onDragStart = {
                dragging = true
                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            },
            onDragStop = {
                dragging = false
                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                dragOrder?.let { order -> onReorder(order.map { it.id }) }
            },
        )
        otherItems(state.others, dimmed = state.quranTextOnly, reorderState = reorderState, onToggle = onToggle)
        item(key = MANAGER) {
            GroupedCard(Modifier.padding(top = 16.dp)) {
                CardRow(
                    icon = painterResource(Res.drawable.ic_add),
                    title = stringResource(Res.string.study_tafsir_picker_more),
                    onClick = onOpenManager,
                )
            }
        }
    }
}

/** The Quran text alone, in a section of its own as in the Ayah app's book list. */
private fun LazyListScope.quranTextItems(
    checked: Boolean,
    onToggle: () -> Unit,
) {
    item(key = HEADER_QURAN_TEXT) {
        // The row under it has the same name; a screen reader would read it twice.
        SectionHeader(
            title = stringResource(Res.string.study_tafsir_quran_text),
            hint = null,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
    item(key = QURAN_TEXT) {
        SourceRow(
            title = stringResource(Res.string.study_tafsir_quran_text),
            subtitle = stringResource(Res.string.study_tafsir_quran_text_subtitle),
            checked = checked,
            onToggle = onToggle,
        )
    }
}

/** The tafsirs that are not chosen, to add; [dimmed] while the Quran text is chosen. */
private fun LazyListScope.otherItems(
    others: List<TafsirSource>,
    dimmed: Boolean,
    reorderState: ReorderableLazyListState,
    onToggle: (String) -> Unit,
) {
    if (others.isEmpty()) return
    item(key = HEADER_OTHERS) {
        SectionHeader(title = stringResource(Res.string.study_tafsir_picker_others), hint = null)
    }
    items(others, key = { it.id }) { source ->
        // Disabled, not left out: a row keeps its key when it is unticked, and the library would still take that
        // key for a place to drop on.
        ReorderableItem(reorderState, key = source.id, enabled = false) {
            SourceRow(
                title = source.title(),
                subtitle = source.subtitle(),
                checked = false,
                onToggle = { onToggle(source.id) },
                dimmed = dimmed,
            )
        }
    }
}

/** The header and the rows of the chosen tafsirs, which a drag reorders; [dimmed] while the Quran text is chosen. */
private fun LazyListScope.selectedItems(
    selected: List<TafsirSource>,
    dimmed: Boolean,
    reorderState: ReorderableLazyListState,
    onToggle: (String) -> Unit,
    onMoveBy: (id: String, offset: Int) -> Unit,
    onDragStart: () -> Unit,
    onDragStop: () -> Unit,
) {
    item(key = HEADER_SELECTED) {
        val hint =
            if (dimmed) Res.string.study_tafsir_picker_quran_text_hint else Res.string.study_tafsir_picker_selected_hint
        SectionHeader(title = stringResource(Res.string.study_tafsir_picker_selected), hint = stringResource(hint))
    }
    if (selected.isEmpty()) {
        item(key = NONE_SELECTED) {
            Text(
                text = stringResource(Res.string.study_tafsir_picker_none),
                fontSize = 15.sp,
                color = AyWaBayanThemeTokens.colors.secondaryText,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
    itemsIndexed(selected, key = { _, source -> source.id }) { index, source ->
        ReorderableItem(reorderState, key = source.id) { isDragging ->
            SelectedRow(
                source = source,
                dimmed = dimmed,
                isDragging = isDragging,
                canMoveUp = index > 0,
                canMoveDown = index < selected.lastIndex,
                onToggle = { onToggle(source.id) },
                onMoveBy = { offset -> onMoveBy(source.id, offset) },
                onDragStart = onDragStart,
                onDragStop = onDragStop,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    hint: String?,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.secondaryText)
        if (hint != null) Text(text = hint, fontSize = 13.sp, color = colors.tertiaryText)
    }
}

/**
 * A chosen tafsir: the row of [SourceRow] with a drag handle at its end, lifted while it is dragged. The handle
 * is left out of the accessibility tree; its actions, which move the row one place up or down for readers who
 * cannot drag, are on the row.
 */
@Composable
private fun ReorderableCollectionItemScope.SelectedRow(
    source: TafsirSource,
    dimmed: Boolean,
    isDragging: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onMoveBy: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDragStop: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp, MaterialTheme.motionScheme.fastEffectsSpec())
    // A shadow barely shows on the dark backgrounds; the outline marks the lifted row in every theme.
    val outline = if (isDragging) BorderStroke(1.dp, colors.tint) else null
    val moveUp = stringResource(Res.string.study_tafsir_picker_move_up)
    val moveDown = stringResource(Res.string.study_tafsir_picker_move_down)
    SourceRow(
        title = source.title(),
        subtitle = source.subtitle(),
        checked = true,
        onToggle = onToggle,
        dimmed = dimmed && !isDragging,
        elevation = elevation,
        border = outline,
        actions =
            buildList {
                if (canMoveUp) add(CustomAccessibilityAction(moveUp) { true.also { onMoveBy(-1) } })
                if (canMoveDown) add(CustomAccessibilityAction(moveDown) { true.also { onMoveBy(1) } })
            },
    ) {
        Box(
            modifier =
                Modifier
                    .size(48.dp)
                    .draggableHandle(onDragStarted = { onDragStart() }, onDragStopped = onDragStop)
                    .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_drag_handle),
                contentDescription = null,
                tint = colors.secondaryText,
            )
        }
    }
}

/**
 * One choice on its own card: a checkbox, the [title] (a tafsir's name) over the [subtitle] (its author, or the
 * kind of section), then [trailing]. The checkbox and the text are the toggle; [trailing] (the drag handle) is
 * outside it, so that a tap on the handle does not untick the row. [dimmed] rows are not shown in the tafsir mode
 * at the moment (the Quran text is chosen) but still take a tap.
 */
@Composable
private fun SourceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    elevation: Dp = 0.dp,
    border: BorderStroke? = null,
    actions: List<CustomAccessibilityAction> = emptyList(),
    trailing: @Composable () -> Unit = {},
) {
    val colors = AyWaBayanThemeTokens.colors
    // Dimming does not reach a screen reader: say that the tafsir is not shown, next to whether it is chosen.
    val hiddenState =
        if (!dimmed) {
            null
        } else if (checked) {
            stringResource(Res.string.study_tafsir_picker_hidden_chosen)
        } else {
            stringResource(Res.string.study_tafsir_picker_hidden_other)
        }
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .alpha(if (dimmed) DIMMED_ALPHA else 1f),
        shape = MaterialTheme.shapes.large,
        color = colors.secondaryGroupedBackground,
        shadowElevation = elevation,
        border = border,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
                        .semantics {
                            if (actions.isNotEmpty()) customActions = actions
                            hiddenState?.let { stateDescription = it }
                        }.heightIn(min = 64.dp)
                        .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The row is the control; the checkbox only shows its state.
                Checkbox(
                    checked = checked,
                    onCheckedChange = null,
                    modifier = Modifier.padding(horizontal = 12.dp),
                    colors =
                        CheckboxDefaults.colors(
                            checkedColor = colors.tint,
                            uncheckedColor = colors.secondaryText,
                            checkmarkColor = colors.secondaryGroupedBackground,
                        ),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text,
                    )
                    Text(text = subtitle, fontSize = 13.sp, color = colors.secondaryText)
                }
            }
            trailing()
        }
    }
}

@Composable
private fun TafsirSource.subtitle(): String =
    when (this) {
        is TafsirSource.Book -> book.authorArabic
        TafsirSource.Irab, TafsirSource.Nozool -> stringResource(Res.string.study_tafsir_picker_section)
    }

private const val DIMMED_ALPHA = 0.45f

// Keys of the list items that are not tafsirs. Tafsir keys are their ids, which never start with `#`.
private const val HEADER_QURAN_TEXT = "#quran-text-header"
private const val QURAN_TEXT = "#quran-text"
private const val HEADER_SELECTED = "#selected"
private const val NONE_SELECTED = "#none"
private const val HEADER_OTHERS = "#others"
private const val MANAGER = "#manager"
