package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentWithReceiverOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.FadingText
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/**
 * A screen of «حفظي»: the title, one scrolling column that stays readable on a tablet, and the one thing to do next
 * at the foot ([foot]), under the thumb however long the column is.
 */
@Composable
internal fun HifzScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    foot: (@Composable ColumnScope.() -> Unit)? = null,
    width: Dp = HifzWidth,
    content: @Composable ColumnScope.() -> Unit,
) {
    HifzFrame(title, onBack, actions, header, foot) { padding ->
        ScrollingColumn(padding, width, rememberScrollState(), content)
    }
}

/**
 * A screen of two parts: one above the other, or beside each other where the window is wide ([WindowShape.wide]), each
 * scrolling by itself. There the foot is under [second], or under [first] with [footFirst].
 *
 * Turning the phone moves the parts without recreating them, as in [SheetColumns]: a question that is open over one
 * stays open. The [foot] goes from one place to another, and what it remembers is kept outside of it.
 */
@Composable
internal fun HifzPanes(
    title: String,
    onBack: () -> Unit,
    foot: (@Composable ColumnScope.() -> Unit)?,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    footFirst: Boolean = false,
    /** Of the whole column, or of [first] where the parts are beside each other. */
    scroll: ScrollState = rememberScrollState(),
) {
    val currentFirst by rememberUpdatedState(first)
    val currentSecond by rememberUpdatedState(second)
    val firstPart = remember { movableContentWithReceiverOf<ColumnScope> { currentFirst() } }
    val secondPart = remember { movableContentWithReceiverOf<ColumnScope> { currentSecond() } }
    val wide = LocalWindowShape.current.wide
    HifzFrame(title, onBack, actions, header, foot.takeUnless { wide }) { padding ->
        // One composition for both layouts: a part cannot be moved into one that is only made when it is measured.
        if (wide) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                val columns = hifzColumns()
                Row(
                    Modifier.widthIn(max = columns.width).fillMaxSize().padding(horizontal = ColumnEdge),
                    horizontalArrangement = Arrangement.spacedBy(columns.gap),
                ) {
                    Pane(foot.takeIf { footFirst }, scroll, Modifier.weight(columns.first)) { firstPart() }
                    Pane(foot.takeUnless { footFirst }, rememberScrollState(), Modifier.weight(columns.second)) {
                        secondPart()
                    }
                }
            }
        } else {
            ScrollingColumn(padding, HifzWidth, scroll) {
                firstPart()
                secondPart()
            }
        }
    }
}

@Composable
private fun ScrollingColumn(
    padding: PaddingValues,
    width: Dp,
    scroll: ScrollState,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        Modifier.fillMaxSize().padding(padding).verticalScroll(scroll),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = width).fillMaxWidth().padding(start = ColumnEdge, end = ColumnEdge, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun Pane(
    foot: (@Composable ColumnScope.() -> Unit)?,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxHeight()) {
        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
        if (foot != null) {
            // Large text on a low screen: an examiner's counts would push their own button out of it.
            Column(
                Modifier
                    .atMostOfHeight(FOOT_SHARE)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = foot,
            )
        }
    }
}

/** No higher than [share] of the height there is, and as low as its content. */
private fun Modifier.atMostOfHeight(share: Float) =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(maxHeight = (constraints.maxHeight * share).toInt()))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/** [HifzScaffold] for a content that scrolls by itself. */
@Composable
internal fun HifzFrame(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    foot: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    // A phone on its side has no height to give a row of its own to the tabs.
    val sideways = LocalWindowShape.current.sideways
    Scaffold(
        containerColor = colors.groupedBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TopAppBar(
                    title = {
                        // A test has the name its reader gave it.
                        FadingText(
                            title,
                            Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            fadeWidth = 40.dp,
                        )
                    },
                    navigationIcon = { BackButton(onClick = onBack, tint = colors.tint) },
                    actions = {
                        if (header != null && sideways) Box(Modifier.widthIn(max = BarHeaderWidth)) { header() }
                        actions()
                    },
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.groupedBackground,
                            titleContentColor = colors.textLegacy,
                        ),
                )
                if (header != null && !sideways) Centred(Modifier.padding(bottom = 12.dp)) { header() }
            }
        },
        bottomBar = {
            if (foot != null) {
                Centred(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                    Column(
                        Modifier.padding(top = 8.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = foot,
                    )
                }
            }
        },
        content = content,
    )
}

@Composable
private fun Centred(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.widthIn(max = HifzWidth).fillMaxWidth().padding(horizontal = 16.dp)) { content() }
    }
}

private const val FOOT_SHARE = 0.75f
private val BarHeaderWidth = 360.dp
