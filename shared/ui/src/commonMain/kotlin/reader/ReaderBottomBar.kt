package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ActionGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupAction
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.ic_display
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_reader_index
import com.haithamassoli.aywabayan.ui.resources.reader_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_display
import com.haithamassoli.aywabayan.ui.resources.reader_listen
import com.haithamassoli.aywabayan.ui.resources.reader_open_index
import com.haithamassoli.aywabayan.ui.resources.reader_page_and_juz
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The bottom bar, docked under the page: the page slider over the actions, starting from the index on the
 * drawer's side. While dragging, a card above the slider names the surahs, page and juz it would open, and a light
 * tick is felt each time the thumb crosses into another surah.
 *
 * @param currentPage read only here, so that turning a page recomposes the slider and not the whole reader.
 * @param guide the surahs and juz of each page; while `null` (still loading, or unreadable) the card names
 *   the page only.
 * @param compact one row with icons alone, for the tafsir mode, whose list needs the height, and low windows.
 * @param session the controls of what runs over the page, such as the automatic scroll. They stay when the rest of
 *   the bar hides, so what they started can always be stopped.
 */
@Composable
internal fun ReaderBottomBar(
    visible: Boolean,
    compact: Boolean,
    currentPage: () -> Int,
    guide: PageGuide?,
    actions: ReaderActions,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    session: (@Composable () -> Unit)? = null,
) {
    val motion = MaterialTheme.motionScheme
    val showing = visible || session != null
    val last = remember { LastShown() }
    if (showing) {
        last.unfolded = visible
        last.session = session
    }
    val unfolded = last.unfolded
    val controls = last.session
    AnimatedVisibility(
        visible = showing,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { it } + fadeOut(motion.defaultEffectsSpec()),
    ) {
        var previewPage by remember { mutableStateOf<Int?>(null) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            previewPage?.let { Box(Modifier.fadesIn(8.dp)) { PagePreviewCard(it, guide) } }
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(AyWaBayanThemeTokens.colors.quranBars, BarShape)
                    .consumeTaps()
                    .windowInsetsPadding(WindowInsets.stableNavigationBars),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.widthIn(max = MaxBarWidth)) { controls?.invoke() }
                AnimatedVisibility(
                    visible = unfolded,
                    enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                    exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.defaultEffectsSpec()),
                ) {
                    val slider: @Composable (Modifier) -> Unit = { space ->
                        SurahTickSlider(
                            currentPage(),
                            guide,
                            { previewPage },
                            { previewPage = it },
                            onNavigateToPage,
                            space,
                        )
                    }
                    val low = LocalWindowInfo.current.containerDpSize.height < LowWindow
                    BarControls(compact || low, controls != null, actions, { previewPage ?: currentPage() }, slider)
                }
            }
        }
    }
}

/** A bar that slides away keeps what it showed: nothing folds, opens or disappears under the finger. */
private class LastShown {
    var unfolded = false
    var session: (@Composable () -> Unit)? = null
}

@Composable
private fun BarControls(
    compact: Boolean,
    running: Boolean,
    actions: ReaderActions,
    shownPage: () -> Int,
    slider: @Composable (Modifier) -> Unit,
) {
    if (compact) {
        CompactControls(actions, slider)
    } else {
        Column(Modifier.widthIn(max = MaxBarWidth)) {
            Row(
                Modifier.height(SliderRowHeight).padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                slider(Modifier.weight(1f))
                PageNumber(shownPage())
            }
            ReaderActionGroup(actions, running)
        }
    }
}

@Composable
private fun SurahTickSlider(
    page: Int,
    guide: PageGuide?,
    preview: () -> Int?,
    onPreview: (Int?) -> Unit,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    PageSlider(
        page = page,
        onPreview = { next ->
            val previous = preview()
            val crossed = previous != null && next != null && guide?.crossesSurah(previous, next) == true
            if (crossed) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
            onPreview(next)
        },
        onPageSelected = onNavigateToPage,
        modifier = modifier,
    )
}

/** The slider already says its page to a screen reader. */
@Composable
private fun PageNumber(page: Int) {
    Text(
        page.toArabicIndicDigits(),
        Modifier.widthIn(min = 48.dp).clearAndSetSemantics {},
        color = AyWaBayanThemeTokens.colors.text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

/**
 * The actions by their icons alone, which leaves the page the height of a line of names. Listening stands out as the
 * main one, until a recitation or a scroll brings a play button of its own.
 */
@Composable
private fun ReaderActionGroup(
    actions: ReaderActions,
    running: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val tonal = IconButtonDefaults.filledIconButtonColors(scheme.primaryContainer, scheme.onPrimaryContainer)
    val main = IconButtonDefaults.filledIconButtonColors(scheme.primary, scheme.onPrimary)
    ActionGroup(
        listOfNotNull(
            readerAction(Res.drawable.ic_reader_index, Res.string.reader_open_index, tonal, actions.index),
            readerAction(
                Res.drawable.ic_headphones,
                Res.string.reader_listen,
                if (running) tonal else main,
                actions.listen,
                share = MAIN_SHARE,
            ),
            actions.scroll?.let {
                readerAction(Res.drawable.ic_auto_scroll, Res.string.reader_auto_scroll, tonal, it)
            },
            readerAction(Res.drawable.ic_display, Res.string.reader_display, tonal, actions.display),
        ),
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    )
}

@Composable
private fun readerAction(
    icon: DrawableResource,
    label: StringResource,
    colors: IconButtonColors,
    onClick: () -> Unit,
    share: Float = 1f,
) = GroupAction(stringResource(label), colors, onClick, share = share) {
    Icon(painterResource(icon), null, Modifier.size(24.dp))
}

private const val MAIN_SHARE = 1.6f

@Composable
private fun CompactControls(
    actions: ReaderActions,
    slider: @Composable (Modifier) -> Unit,
) {
    Row(
        Modifier.widthIn(max = MaxBarWidth).height(BarHeight).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(Res.drawable.ic_reader_index, Res.string.reader_open_index, actions.index)
        BarButton(Res.drawable.ic_headphones, Res.string.reader_listen, actions.listen)
        slider(Modifier.weight(1f).padding(horizontal = 8.dp))
        actions.scroll?.let { BarButton(Res.drawable.ic_auto_scroll, Res.string.reader_auto_scroll, it) }
        BarButton(Res.drawable.ic_display, Res.string.reader_display, actions.display)
    }
}

/** The page shows behind the corners: the bar is a sheet over it, at the foot of the screen. */
private val BarShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** On a tablet the controls stay together at the centre instead of spreading to both edges. */
private val MaxBarWidth = 640.dp
private val SliderRowHeight = 52.dp

/** A phone held sideways: two rows would cover a third of it. */
private val LowWindow = 480.dp

/**
 * The slider's preview of [page]: the names of its surahs over «الصفحة ٥٠ · الجزء ٣». A page holding several
 * surahs names them all («البلد · الشمس · الليل»), shrinking the line to fit; without a [guide] the card names
 * the page alone, as before the guide existed.
 */
@Composable
private fun PagePreviewCard(
    page: Int,
    guide: PageGuide?,
) {
    val colors = AyWaBayanThemeTokens.colors
    val surahNames = guide?.surahsOn(page).orEmpty().map { it.nameArabic }
    val juz = guide?.juzOf(page)
    val pageLine =
        if (juz != null) {
            stringResource(Res.string.reader_page_and_juz, page.toArabicIndicDigits(), juz.toArabicIndicDigits())
        } else {
            stringResource(Res.string.reader_page_number, page.toArabicIndicDigits())
        }
    Column(
        modifier =
            Modifier
                .padding(bottom = 8.dp)
                .width(264.dp)
                .heightIn(min = 72.dp)
                .background(colors.quranSecondaryBackground, MaterialTheme.shapes.extraLarge)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (surahNames.isEmpty()) {
            Text(text = pageLine, color = colors.text, style = MaterialTheme.typography.titleMediumEmphasized)
        } else {
            BasicText(
                text = surahNames.joinToString(SURAH_SEPARATOR),
                style =
                    MaterialTheme.typography.titleMediumEmphasized.copy(
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        textDirection = TextDirection.Content,
                    ),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 18.sp),
            )
            Text(text = pageLine, color = colors.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private const val SURAH_SEPARATOR = " · "
