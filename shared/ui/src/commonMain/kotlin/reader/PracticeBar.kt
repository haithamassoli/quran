package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.practice_auto
import com.haithamassoli.aywabayan.ui.resources.practice_hide
import com.haithamassoli.aywabayan.ui.resources.practice_more
import com.haithamassoli.aywabayan.ui.resources.practice_next_page
import com.haithamassoli.aywabayan.ui.resources.practice_pause
import com.haithamassoli.aywabayan.ui.resources.practice_previous_page
import com.haithamassoli.aywabayan.ui.resources.practice_show
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Never wait for page metadata to enter the mode: even the loading state hides all the words. */
@Composable
internal fun rememberPractice(
    viewModel: ReaderViewModel,
    number: Int,
): Memorization {
    var page by remember(viewModel, number) { mutableStateOf(viewModel.pages.cached(number)) }
    LaunchedEffect(viewModel, number) {
        if (page == null) page = viewModel.pages.load(number)
    }
    return remember(number, page) {
        val words =
            page
                ?.page
                ?.lines
                .orEmpty()
                .flatMap { line -> line.words.map { it.word } }
        Memorization(number, words, viewModel.practiceOptions, viewModel::savePractice)
    }
}

internal enum class PracticeDialog { TOUR, OPTIONS, SPEED, MARKS }

@Composable
internal fun PracticeBar(
    practice: Memorization,
    paused: Boolean,
    navigate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dialog by remember(practice) {
        mutableStateOf(if (practice.options.introduced) null else PracticeDialog.TOUR)
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle == Lifecycle.State.RESUMED
    if (resumed && practice.options.keepAwake) KeepScreenAwake()
    val sheetOpen = dialog != null || practice.choosingColor != null
    LaunchedEffect(practice, practice.playing, resumed, paused, sheetOpen) {
        if (resumed && !paused && !sheetOpen) {
            while (practice.playing) {
                delay(practice.options.tenths * MILLIS_PER_TENTH)
                practice.advance()
            }
        }
    }
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.quranSecondaryBackground)
            .windowInsetsPadding(WindowInsets.stableNavigationBars)
            .height(BarHeight),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PracticeButton(Res.string.practice_show, "+", practice::showPage) { practice.step(true) }
        PracticeButton(Res.string.practice_hide, "−", practice::reset) { practice.step(false) }
        if (practice.playing) {
            PracticeButton(Res.string.practice_pause, "Ⅱ") { practice.playing = false }
        } else {
            IconButton(onClick = { dialog = PracticeDialog.SPEED }) {
                Icon(
                    painterResource(Res.drawable.ic_study_play),
                    stringResource(Res.string.practice_auto),
                    tint = colors.tint,
                )
            }
        }
        TurnPage(false, practice.page > 1) { navigate(practice.page - 1) }
        TurnPage(true, practice.page < Mushaf.PAGE_COUNT) { navigate(practice.page + 1) }
        PracticeButton(Res.string.practice_more, "⋯") { dialog = PracticeDialog.OPTIONS }
    }
    PracticeDialogs(dialog, practice, navigate) { dialog = it }
}

@Composable
internal fun PracticeButton(
    label: StringResource,
    symbol: String,
    hold: (() -> Unit)? = null,
    click: () -> Unit,
) {
    val description = stringResource(label)
    Box(
        Modifier.size(48.dp).clip(CircleShape).combinedClickable(
            role = Role.Button,
            onLongClick = hold,
            onClick = click,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            Modifier.clearAndSetSemantics { contentDescription = description },
            color = AyWaBayanThemeTokens.colors.tint,
            fontSize = 26.sp,
        )
    }
}

@Composable
private fun TurnPage(
    next: Boolean,
    enabled: Boolean,
    click: () -> Unit,
) {
    IconButton(onClick = click, enabled = enabled) {
        Icon(
            painterResource(Res.drawable.ic_study_chevron),
            stringResource(if (next) Res.string.practice_next_page else Res.string.practice_previous_page),
            Modifier.mirroredInRtl().rotate(if (next) 0f else HALF_TURN),
        )
    }
}

private const val MILLIS_PER_TENTH = 100L

private const val HALF_TURN = 180f
