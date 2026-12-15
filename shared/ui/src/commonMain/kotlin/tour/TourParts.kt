package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.tour_task_done
import com.haithamassoli.aywabayan.ui.resources.tour_task_now
import com.haithamassoli.aywabayan.ui.resources.tour_tasks
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Scrolls a step that is taller than a small phone, and lets [arrangement] place it when it is not. */
@Composable
internal fun StepColumn(
    arrangement: Arrangement.Vertical = Arrangement.spacedBy(18.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).fillMaxWidth(),
            verticalArrangement = arrangement,
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

/** The title and the line under it, as every lesson opens. */
@Composable
internal fun LessonIntro(
    title: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.7.em),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The page-coloured card a lesson is practised on. */
@Composable
internal fun PracticeCard(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .background(AyWaBayanThemeTokens.colors.quranBackground, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        content = content,
    )
}

/**
 * The tasks of a lesson. A row fills and gets a check once tried, and says so in words, so the state never rests on
 * colour; the first open task says «الآن». None of them gates the next step.
 */
@Composable
internal fun TaskList(
    tasks: List<Pair<TourTask, String>>,
    done: Set<TourTask>,
) {
    val label = stringResource(Res.string.tour_tasks)
    val current = tasks.firstOrNull { it.first !in done }?.first
    Column(
        Modifier.semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tasks.forEach { (task, text) ->
            TaskRow(text, task in done, task == current)
        }
    }
}

@Composable
private fun TaskRow(
    text: String,
    done: Boolean,
    current: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val background by animateColorAsState(
        if (done) colors.primaryContainer else colors.surfaceContainer,
        motion.defaultEffectsSpec(),
    )
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(background, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(26.dp)
                .background(if (done) colors.primary else colors.surfaceContainer, CircleShape)
                .border(2.dp, if (done) colors.primary else colors.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(16.dp), tint = colors.onPrimary)
        }
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        val state =
            when {
                done -> stringResource(Res.string.tour_task_done)
                current -> stringResource(Res.string.tour_task_now)
                else -> null
            }
        if (state != null) {
            Text(state, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
    }
}

/**
 * A short instruction floating over a practice card. Screen readers get the same words from the task list. Not a
 * Surface: a Surface takes the touches, and a reader who taps the bubble means the page under it.
 */
@Composable
internal fun HintBubble(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier
            .clearAndSetSemantics {}
            .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.inverseOnSurface,
    )
}

/** A floating panel over a practice card: the search result, the swatches, the mode list. */
@Composable
internal fun PracticePanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(6.dp), content = content)
    }
}

/** The height of the practice cards with a page and bars over it, as tall as the mockups' cards. */
internal val CARD_HEIGHT = 318.dp

/** Panels open from a little smaller than their size, like the reader's menus. */
internal const val POP_SCALE = 0.92f
