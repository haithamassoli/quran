package com.haithamassoli.aywabayan.ui.study.share

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.ShareFormat
import com.haithamassoli.aywabayan.data.settings.ShareImageTheme
import com.haithamassoli.aywabayan.data.settings.SharePreferences
import com.haithamassoli.aywabayan.data.settings.ShareScript
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.reader.readerMode
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_copy
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_study_share
import com.haithamassoli.aywabayan.ui.resources.share_as
import com.haithamassoli.aywabayan.ui.resources.share_few
import com.haithamassoli.aywabayan.ui.resources.share_format_image
import com.haithamassoli.aywabayan.ui.resources.share_format_text
import com.haithamassoli.aywabayan.ui.resources.share_from
import com.haithamassoli.aywabayan.ui.resources.share_image
import com.haithamassoli.aywabayan.ui.resources.share_image_too_long
import com.haithamassoli.aywabayan.ui.resources.share_link
import com.haithamassoli.aywabayan.ui.resources.share_link_attach
import com.haithamassoli.aywabayan.ui.resources.share_link_attach_summary
import com.haithamassoli.aywabayan.ui.resources.share_link_copy
import com.haithamassoli.aywabayan.ui.resources.share_link_same_mode
import com.haithamassoli.aywabayan.ui.resources.share_many
import com.haithamassoli.aywabayan.ui.resources.share_one
import com.haithamassoli.aywabayan.ui.resources.share_range
import com.haithamassoli.aywabayan.ui.resources.share_save
import com.haithamassoli.aywabayan.ui.resources.share_save_denied
import com.haithamassoli.aywabayan.ui.resources.share_save_failed
import com.haithamassoli.aywabayan.ui.resources.share_saved
import com.haithamassoli.aywabayan.ui.resources.share_script
import com.haithamassoli.aywabayan.ui.resources.share_script_full
import com.haithamassoli.aywabayan.ui.resources.share_script_none
import com.haithamassoli.aywabayan.ui.resources.share_script_partial
import com.haithamassoli.aywabayan.ui.resources.share_script_uthmani
import com.haithamassoli.aywabayan.ui.resources.share_show_app_name
import com.haithamassoli.aywabayan.ui.resources.share_show_app_name_summary
import com.haithamassoli.aywabayan.ui.resources.share_tafsir
import com.haithamassoli.aywabayan.ui.resources.share_tafsir_book
import com.haithamassoli.aywabayan.ui.resources.share_tafsir_none
import com.haithamassoli.aywabayan.ui.resources.share_text_too_long
import com.haithamassoli.aywabayan.ui.resources.share_theme
import com.haithamassoli.aywabayan.ui.resources.share_theme_dark
import com.haithamassoli.aywabayan.ui.resources.share_theme_light
import com.haithamassoli.aywabayan.ui.resources.share_to
import com.haithamassoli.aywabayan.ui.resources.share_two
import com.haithamassoli.aywabayan.ui.resources.study_share
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What the share page can be asked to do; the sheet answers them with the platform's share UI and photos. */
internal interface AyahShareActions {
    fun setFirst(ayah: Int)

    fun setLast(ayah: Int)

    fun update(transform: (SharePreferences) -> SharePreferences)

    /** Whether the link opens the mode the reader is in. */
    fun openSameMode(same: Boolean)

    fun copyLink()

    fun share()

    fun save()
}

/** Where saving the image stands, shown on the save button and under it. */
internal sealed interface SaveState {
    data object Idle : SaveState

    data object Saving : SaveState

    data class Done(
        val result: SaveResult,
    ) : SaveState
}

/**
 * The share page of the ayah sheet: a live preview of what will be sent, then the choices, grouped as the settings
 * are (Material 3 Expressive segmented lists): image or text, the ayahs, and the options of the chosen format. The
 * share button stays at the bottom, with «حفظ» beside it for an image.
 *
 * @param busy the image is being made: both buttons wait for it.
 */
@Composable
internal fun ColumnScope.AyahShareContent(
    state: AyahShareUiState,
    layer: GraphicsLayer,
    saveState: SaveState,
    busy: Boolean,
    actions: AyahShareActions,
    onBack: () -> Unit,
) {
    val preferences = state.preferences
    val image = preferences.format == ShareFormat.IMAGE
    var imageReady by remember { mutableStateOf(false) }
    SheetHeader(
        title = {
            BackButton(onClick = onBack, tint = AyWaBayanThemeTokens.colors.tint)
            Text(
                text = stringResource(Res.string.study_share),
                fontSize = 22.sp,
                style = LocalTextStyle.current.asHeading(),
                fontWeight = FontWeight.SemiBold,
                color = AyWaBayanThemeTokens.colors.text,
            )
        },
    )
    Column(
        Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Spacer(Modifier.size(16.dp))
        Preview(state, layer, onImageReady = { imageReady = it })
        SettingsCategory(stringResource(Res.string.share_as))
        FormatChoice(image, actions)
        SettingsCategory(stringResource(Res.string.share_range))
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            AyahStepper(Res.string.share_from, state.range.first, state.surah.ayahCount, index = 0, actions::setFirst)
            AyahStepper(Res.string.share_to, state.range.last, state.surah.ayahCount, index = 1, actions::setLast)
        }
        if (image) ImageOptions(preferences, actions) else TextOptions(state, actions)
        LinkOptions(state, actions)
        Warning(state)
    }
    ShareButtons(
        count = state.count,
        image = image,
        enabled = state.canShare && !busy && (!image || imageReady),
        saveState = saveState,
        actions = actions,
    )
}

/** The picture itself, or the first lines of the text, as the other app will receive them. */
@Composable
private fun Preview(
    state: AyahShareUiState,
    layer: GraphicsLayer,
    onImageReady: (Boolean) -> Unit,
) {
    val preferences = state.preferences
    val ayahs = state.ayahs
    when {
        ayahs == null -> {
            Row(Modifier.fillMaxWidth().height(PreviewMaxHeight), horizontalArrangement = Arrangement.Center) {
                LoadingIndicator(Modifier.align(Alignment.CenterVertically), color = AyWaBayanThemeTokens.colors.tint)
            }
            SideEffect { onImageReady(false) }
        }

        preferences.format == ShareFormat.IMAGE -> {
            AyahShareImagePreview(
                content =
                    AyahShareImage(
                        ayahs = ayahs.fittingAnImage(),
                        titleCodePoint = state.titleCodePoint,
                        basmala = state.basmala,
                        theme = preferences.imageTheme,
                        showAppName = preferences.showAppName,
                    ),
                layer = layer,
                maxHeight = PreviewMaxHeight,
                onReady = onImageReady,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        else -> {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
                // Fixed, as the picture's frame is, so that adding ayahs does not move the controls; the text scrolls
                // inside it, tafsir and all.
                modifier = Modifier.fillMaxWidth().height(TextPreviewHeight),
            ) {
                Text(
                    text = (state.message ?: ayahShareText(ayahs, preferences.script)).take(PREVIEW_CHARACTERS),
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    // The ayahs as the other app will write them: in the system's font, not in the interface font.
                    fontFamily = FontFamily.Default,
                    fontSize = 17.sp,
                    lineHeight = 30.sp,
                    color = AyWaBayanThemeTokens.colors.text,
                )
            }
            SideEffect { onImageReady(false) }
        }
    }
}

@Composable
private fun ImageOptions(
    preferences: SharePreferences,
    actions: AyahShareActions,
) {
    SettingsCategory(stringResource(Res.string.share_image))
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SettingsChoicesRow(
            title = stringResource(Res.string.share_theme),
            labels = listOf(stringResource(Res.string.share_theme_light), stringResource(Res.string.share_theme_dark)),
            selectedIndex = preferences.imageTheme.ordinal,
            onSelect = { index -> actions.update { it.copy(imageTheme = ShareImageTheme.entries[index]) } },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
        )
        SettingsSwitchRow(
            title = stringResource(Res.string.share_show_app_name),
            summary = stringResource(Res.string.share_show_app_name_summary),
            checked = preferences.showAppName,
            onCheckedChange = { show -> actions.update { it.copy(showAppName = show) } },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
        )
    }
}

@Composable
private fun TextOptions(
    state: AyahShareUiState,
    actions: AyahShareActions,
) {
    SettingsCategory(stringResource(Res.string.share_script))
    // A sample of the first ayah in each script: the reader picks by what they see, as in the Ayah app.
    val first = state.loaded?.firstOrNull()
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ShareScript.entries.forEachIndexed { index, script ->
            val chosen = state.preferences.script == script
            SegmentedListItem(
                onClick = { actions.update { it.copy(script = script) } },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = ShareScript.entries.size),
                colors = settingsItemColors(),
                modifier =
                    Modifier.semantics {
                        role = Role.RadioButton
                        selected = chosen
                    },
                supportingContent = { Text(stringResource(script.label)) },
                verticalAlignment = Alignment.CenterVertically,
                trailingContent = { MenuCheck(chosen) },
            ) {
                Text(
                    first?.inScript(script)?.sample() ?: stringResource(script.label),
                    fontFamily = FontFamily.Default,
                    fontSize = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    SettingsCategory(stringResource(Res.string.share_tafsir))
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            Choice<TafsirBook?>(
                selected = state.chosenTafsir,
                values = listOf(null) + state.tafsirBooks,
                label = { book -> book?.nameArabic ?: stringResource(Res.string.share_tafsir_none) },
                change = { book -> actions.update { it.copy(tafsir = book?.slug) } },
            )
        },
    ) {
        Text(stringResource(Res.string.share_tafsir_book))
    }
}

/** The link that goes with the image or the text, or alone. */
@Composable
private fun LinkOptions(
    state: AyahShareUiState,
    actions: AyahShareActions,
) {
    // The reading mode is what a link opens in anyway.
    val mode = state.mode?.takeIf { it != LinkMode.READING }
    val rows = if (mode == null) 2 else 3
    SettingsCategory(stringResource(Res.string.share_link))
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SettingsSwitchRow(
            title = stringResource(Res.string.share_link_attach),
            summary = stringResource(Res.string.share_link_attach_summary),
            checked = state.preferences.link,
            onCheckedChange = { attach -> actions.update { it.copy(link = attach) } },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = rows),
        )
        if (mode != null) {
            SettingsSwitchRow(
                title = stringResource(Res.string.share_link_same_mode),
                summary = stringResource(mode.readerMode.label),
                checked = state.sameMode,
                onCheckedChange = actions::openSameMode,
                shapes = ListItemDefaults.segmentedShapes(index = 1, count = rows),
            )
        }
        SegmentedListItem(
            onClick = actions::copyLink,
            shapes = ListItemDefaults.segmentedShapes(index = rows - 1, count = rows),
            colors = settingsItemColors(),
            verticalAlignment = Alignment.CenterVertically,
            leadingContent = {
                Icon(
                    painterResource(Res.drawable.ic_copy),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = AyWaBayanThemeTokens.colors.tint,
                )
            },
        ) {
            Text(stringResource(Res.string.share_link_copy))
        }
    }
}

/** Why the share button is off when the choice is too long to send. */
@Composable
private fun Warning(state: AyahShareUiState) {
    val image = state.preferences.format == ShareFormat.IMAGE
    val message =
        when {
            image && state.imageTooLong -> Res.string.share_image_too_long
            !image && state.textTooLong -> Res.string.share_text_too_long
            else -> null
        }
    AnimatedVisibility(message != null) {
        if (message != null) {
            Text(
                stringResource(message),
                modifier =
                    Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp).semantics {
                        liveRegion =
                            LiveRegionMode.Polite
                    },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * «حفظ» and the share button, which names how many ayahs go: «مشاركة ٣ آيات». The save button turns into «حُفظت»
 * with a check for a moment once the picture is in the photos.
 */
@Composable
private fun ShareButtons(
    count: Int,
    image: Boolean,
    enabled: Boolean,
    saveState: SaveState,
    actions: AyahShareActions,
) {
    Surface(color = AyWaBayanThemeTokens.colors.groupedBackground) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            val failure = (saveState as? SaveState.Done)?.result?.takeIf { it != SaveResult.SAVED }
            // The message folds away with the words it had, after a new attempt or a new picture took its failure back.
            var told by remember { mutableStateOf(failure) }
            if (failure != null) told = failure
            AnimatedVisibility(image && failure != null) {
                val message =
                    if (told == SaveResult.DENIED) {
                        Res.string.share_save_denied
                    } else {
                        Res.string.share_save_failed
                    }
                Text(
                    stringResource(message),
                    modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val height = ButtonDefaults.MediumContainerHeight
                if (image) {
                    FilledTonalButton(
                        onClick = actions::save,
                        enabled = enabled && saveState != SaveState.Saving,
                        shapes = ButtonDefaults.shapesFor(height),
                        contentPadding = ButtonDefaults.contentPaddingFor(height),
                        modifier = Modifier.heightIn(min = height),
                    ) {
                        val saved = saveState == SaveState.Done(SaveResult.SAVED)
                        ButtonLabel(
                            icon = if (saved) Res.drawable.ic_check else Res.drawable.ic_download_recitation,
                            text = stringResource(if (saved) Res.string.share_saved else Res.string.share_save),
                            height = height,
                        )
                    }
                }
                Button(
                    onClick = actions::share,
                    enabled = enabled,
                    shapes = ButtonDefaults.shapesFor(height),
                    contentPadding = ButtonDefaults.contentPaddingFor(height),
                    modifier = Modifier.weight(1f).heightIn(min = height),
                ) {
                    ButtonLabel(
                        icon = Res.drawable.ic_study_share,
                        text = countString(count, ShareCounts, count.toArabicIndicDigits()),
                        height = height,
                    )
                }
            }
        }
    }
}

/** An icon and a label sized for a button of [height], as Material's medium buttons space them. */
@Composable
private fun ButtonLabel(
    icon: DrawableResource,
    text: String,
    height: Dp,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
        )
        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        Text(text, style = ButtonDefaults.textStyleFor(height), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** «صورة» or «نص». */
@Composable
private fun FormatChoice(
    image: Boolean,
    actions: AyahShareActions,
) {
    ConnectedChoices(
        labels = listOf(stringResource(Res.string.share_format_image), stringResource(Res.string.share_format_text)),
        selectedIndex = if (image) 0 else 1,
        onSelect = { index ->
            val format = if (index == 0) ShareFormat.IMAGE else ShareFormat.TEXT
            actions.update { it.copy(format = format) }
        },
    )
}

/** The first words of an ayah, enough to see how it is spelled. */
private fun String.sample(): String = split(' ').take(SAMPLE_WORDS).joinToString(" ")

/**
 * The ayahs a picture can hold. A longer range shows its start only, under the warning that it cannot be shared, rather
 * than laying out and recording pages of text again on every step of the range.
 */
private fun List<AyahTexts>.fittingAnImage(): List<AyahTexts> {
    var characters = 0
    val fitting =
        takeWhile { ayah ->
            characters += ayah.uthmani.length
            characters <= AyahShareUiState.IMAGE_TEXT_LIMIT
        }
    return fitting.ifEmpty { take(1) }
}

private val ShareScript.label: StringResource
    get() =
        when (this) {
            ShareScript.UTHMANI -> Res.string.share_script_uthmani
            ShareScript.FULL -> Res.string.share_script_full
            ShareScript.PARTIAL -> Res.string.share_script_partial
            ShareScript.NONE -> Res.string.share_script_none
        }

private val ShareCounts =
    CountForms(Res.string.share_one, Res.string.share_two, Res.string.share_few, Res.string.share_many)

/** The whole picture fits on a phone's screen with the format choice under it. */
private val PreviewMaxHeight = 360.dp

/** Six lines of 30 sp and the padding around them. */
private val TextPreviewHeight = 212.dp

/** More than anyone reads in a preview; a long tafsir over many ayahs would take a while to lay out whole. */
private const val PREVIEW_CHARACTERS = 4_000
private const val SAMPLE_WORDS = 4
