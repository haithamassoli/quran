package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.components.selectedMenuItemColors
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.string
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_summary
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_pages_map
import com.haithamassoli.aywabayan.ui.resources.ic_palette
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_library
import com.haithamassoli.aywabayan.ui.resources.ic_text_mushaf
import com.haithamassoli.aywabayan.ui.resources.ic_visibility_off
import com.haithamassoli.aywabayan.ui.resources.listening_mode
import com.haithamassoli.aywabayan.ui.resources.practice_enter
import com.haithamassoli.aywabayan.ui.resources.reader_mode_and_display
import com.haithamassoli.aywabayan.ui.resources.reader_mode_and_display_current
import com.haithamassoli.aywabayan.ui.resources.reader_reading
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_toggle
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_title
import com.haithamassoli.aywabayan.ui.resources.tajweed_mode
import com.haithamassoli.aywabayan.ui.resources.text_mushaf_mode
import com.haithamassoli.aywabayan.ui.resources.text_mushaf_mode_summary
import com.haithamassoli.aywabayan.ui.study.TafsirModeTitle
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The four saved views plus the memorization and listening sessions over them. A session is not a view: it is
 * remembered apart ([com.haithamassoli.aywabayan.data.settings.OpenSessions]), and leaving it shows the view again.
 */
internal enum class ReaderMode(
    val label: StringResource,
    val icon: DrawableResource,
    /** The icon reads like text, from the start: mirrored in the RTL layout. */
    val directional: Boolean = false,
    /** The view the next launch opens; null for a session, which is remembered apart. */
    val saved: PageMode? = null,
    /** A line under the name in the mode menu, for a mode whose name does not say what it does. */
    val summary: StringResource? = null,
) {
    READING(Res.string.reader_reading, Res.drawable.ic_menu_book, saved = PageMode.READING),
    TAJWEED(Res.string.tajweed_mode, Res.drawable.ic_palette, saved = PageMode.TAJWEED),
    TEXT(
        Res.string.text_mushaf_mode,
        Res.drawable.ic_text_mushaf,
        saved = PageMode.TEXT,
        summary = Res.string.text_mushaf_mode_summary,
    ),
    TAFSIR(
        Res.string.study_tafsir_mode_toggle,
        Res.drawable.ic_reader_tafsir,
        directional = true,
        saved = PageMode.TAFSIR,
    ),
    PRACTICE(Res.string.practice_enter, Res.drawable.ic_visibility_off),
    LISTENING(Res.string.listening_mode, Res.drawable.ic_headphones),
    ;

    /**
     * Its pages are lists of text that scroll, not mushaf pages: the tafsir mode and the text mushaf. They turn one
     * page at a time, the recitation does not turn them, and the reader's two fingers size their text.
     */
    val textPages: Boolean get() = this == TAFSIR || this == TEXT

    /** The bars stay over the page: a tap in the tafsir mode is for the tafsirs' cards. */
    val keepsBars: Boolean get() = this == TAFSIR

    /**
     * The modes that follow the reader's voice ([VoiceFollow]): the mushaf and the text mushaf. The tafsir mode is
     * read at the reader's own pace, and the memorization has its own take.
     */
    val followsVoice: Boolean get() = this == READING || this == TAJWEED || this == TEXT

    companion object {
        fun current(
            mode: PageMode,
            practice: Boolean,
        ) = when {
            practice -> PRACTICE
            mode == PageMode.TAFSIR -> TAFSIR
            mode == PageMode.TEXT -> TEXT
            mode == PageMode.TAJWEED -> TAJWEED
            else -> READING
        }
    }
}

@Composable
internal fun ReaderAwake(setting: StateFlow<Boolean>) {
    val enabled by setting.collectAsStateWithLifecycle()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (enabled && lifecycle == Lifecycle.State.RESUMED) KeepScreenAwake()
}

/**
 * The title of the top bar: the current mode, which opens a short menu of the modes right under it. In the
 * tafsir mode the names of the chosen tafsirs already say where the reader is, so the mode shrinks to its icon and
 * leaves them the room.
 */
@Composable
internal fun ModeTitle(
    mode: ReaderMode,
    openTafsirs: () -> Unit,
    select: (ReaderMode) -> Unit,
    openHifz: () -> Unit,
    onOpenMenu: () -> Unit,
    popups: ReaderPopups,
) {
    var open by remember { mutableStateOf(false) }
    popups.Track(open)
    val tint = MaterialTheme.colorScheme.onPrimaryContainer
    val rotation by animateFloatAsState(if (open) -DOWN else DOWN, MaterialTheme.motionScheme.fastSpatialSpec())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
            FilledTonalButton(
                onClick = {
                    onOpenMenu()
                    open = true
                },
                shapes = ButtonDefaults.shapes(),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = tint,
                    ),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                if (mode == ReaderMode.TAFSIR) {
                    ModeIcon(mode, tint, stringResource(mode.label))
                } else {
                    Text(
                        stringResource(mode.label),
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.rotate(rotation))
            }
            ModeMenu(
                open,
                mode,
                { open = false },
                openHifz = {
                    open = false
                    openHifz()
                },
            ) { choice ->
                open = false
                if (choice != mode) select(choice)
            }
        }
        if (mode == ReaderMode.TAJWEED) TajweedKeyButton(onOpenMenu, popups)
        if (mode == ReaderMode.TAFSIR) TafsirModeTitle(onClick = openTafsirs, modifier = Modifier.weight(1f))
    }
}

/**
 * The mode and the display in a side rail ([ReaderRails]), as one button: the icon of the mode over a small chevron,
 * on the tonal colours of [ModeTitle], opening «القراءة والعرض» ([DisplaySheet] with the modes). A rail has no room
 * for a title, and two buttons that both change how the page looks, a mode and «العرض», read as one thing there.
 * What the title adds beside the mode, the key of the tajweed colours or the chosen tafsirs, follows it as a button
 * of its own.
 */
@Composable
internal fun ModeRailButton(
    mode: ReaderMode,
    openTafsirs: () -> Unit,
    openSheet: () -> Unit,
    onOpenKey: () -> Unit,
    popups: ReaderPopups,
) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(Res.string.reader_mode_and_display)
    val described = stringResource(Res.string.reader_mode_and_display_current, stringResource(mode.label))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LabelledOnLongPress(name) {
            FilledTonalIconButton(
                onClick = openSheet,
                modifier = Modifier.size(width = 48.dp, height = 56.dp).semantics { contentDescription = described },
                shapes = IconButtonDefaults.shapes(),
                colors =
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                    ),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ModeIcon(mode, scheme.onPrimaryContainer)
                    // The chevron says it opens something, which the tonal colours alone read as a pressed state.
                    Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.size(14.dp).rotate(DOWN))
                }
            }
        }
        if (mode == ReaderMode.TAJWEED) TajweedKeyButton(onOpenKey, popups)
        if (mode == ReaderMode.TAFSIR) {
            ToolbarButton(Res.drawable.ic_study_library, Res.string.study_tafsir_picker_title, openTafsirs, tint = true)
        }
    }
}

@Composable
private fun ModeMenu(
    open: Boolean,
    selected: ReaderMode,
    dismiss: () -> Unit,
    openHifz: () -> Unit,
    select: (ReaderMode) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val itemColors = selectedMenuItemColors()
    DropdownMenuPopup(
        expanded = open,
        onDismissRequest = dismiss,
        modifier = Modifier.verticalScroll(rememberScrollState()),
    ) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShapes(), border = colors.edgeStroke) {
            ReaderMode.entries.forEachIndexed { index, mode ->
                val chosen = mode == selected
                SelectableDropdownMenuItem(
                    selected = chosen,
                    colors = itemColors,
                    onClick = { select(mode) },
                    text = { Text(stringResource(mode.label)) },
                    supportingText = mode.summary?.let { summary -> { Text(stringResource(summary)) } },
                    shapes = MenuDefaults.itemShape(index, ReaderMode.entries.size),
                    leadingIcon = { ModeIcon(mode, if (chosen) colors.tint else colors.text) },
                    trailingContent = { MenuCheck(chosen) },
                )
            }
        }
        // Apart from the modes: it is a screen of its own, and nothing of the page changes with it.
        Spacer(Modifier.height(MenuDefaults.GroupSpacing))
        DropdownMenuGroup(shapes = MenuDefaults.groupShapes(), border = colors.edgeStroke) {
            DropdownMenuItem(
                onClick = openHifz,
                text = { Text(stringResource(Res.string.hifz_title)) },
                supportingText = { Text(stringResource(Res.string.hifz_summary)) },
                shape = MenuDefaults.standaloneItemShape,
                leadingIcon = { Icon(painterResource(Res.drawable.ic_pages_map), null, tint = colors.text) },
            )
        }
    }
}

@Composable
internal fun ModeIcon(
    mode: ReaderMode,
    tint: Color,
    description: String? = null,
) {
    Icon(
        painterResource(mode.icon),
        description,
        if (mode.directional) Modifier.size(24.dp).mirroredInRtl() else Modifier.size(24.dp),
        tint = tint,
    )
}

private const val DOWN = 90f
