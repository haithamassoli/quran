package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.progress.ProgressReport
import com.haithamassoli.aywabayan.core.progress.ProgressSpan
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.hifz.HifzPanes
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_share
import com.haithamassoli.aywabayan.ui.resources.progress_report_failed
import com.haithamassoli.aywabayan.ui.resources.progress_report_hint
import com.haithamassoli.aywabayan.ui.resources.progress_report_nothing
import com.haithamassoli.aywabayan.ui.resources.progress_report_share
import com.haithamassoli.aywabayan.ui.resources.progress_report_title
import com.haithamassoli.aywabayan.ui.resources.wird_month
import com.haithamassoli.aywabayan.ui.resources.wird_week
import com.haithamassoli.aywabayan.ui.resources.wird_year
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

/** «التقرير»: the page as it will be sent, for the week, the month or the year, and the button that sends it. */
@Composable
internal fun ReportScreen(
    back: () -> Unit,
    viewModel: ReportViewModel = koinViewModel(),
) {
    val report = viewModel.report.collectAsStateWithLifecycle().value
    val span by viewModel.span.collectAsStateWithLifecycle()
    val sharer = rememberPdfSharer()
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val logger = koinInject<Logger>()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val share: (ProgressReport) -> Unit = { of ->
        scope.launch {
            busy = true
            failed = false
            try {
                failed =
                    attemptOrNull({ sharer.share(layer.toImageBitmap(), of.fileName()) }) { e ->
                        logger.e(e) { "Could not share the report" }
                    } == null
            } finally {
                busy = false
            }
        }
    }
    HifzPanes(
        stringResource(Res.string.progress_report_title),
        back,
        foot = {
            if (failed) Quiet(stringResource(Res.string.progress_report_failed))
            PrimaryButton(
                stringResource(Res.string.progress_report_share),
                { report?.let(share) },
                enabled = report != null && !report.empty && !busy,
                icon = Res.drawable.ic_study_share,
            )
        },
        first = {
            ConnectedChoices(Spans.map { stringResource(it) }, span.ordinal, {
                viewModel.choose(ProgressSpan.entries[it])
            })
            Quiet(
                stringResource(
                    if (report?.empty ==
                        true
                    ) {
                        Res.string.progress_report_nothing
                    } else {
                        Res.string.progress_report_hint
                    },
                ),
            )
        },
        second = { if (report != null && !report.empty) Preview(report, layer) },
        footFirst = true,
    )
}

/**
 * The page scaled down to the width there is, and recorded into [layer] at full size: what is sent is what is seen. It
 * is laid out at [EXPORT_DENSITY] whatever the device and its size of text.
 */
@Composable
private fun Preview(
    report: ProgressReport,
    layer: GraphicsLayer,
) {
    Box(
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val width = (A4_WIDTH * EXPORT_DENSITY).roundToInt()
            val height = (A4_HEIGHT * EXPORT_DENSITY).roundToInt()
            val page = measurable.measure(Constraints.fixed(width, height))
            val scale = constraints.maxWidth.toFloat() / width
            layout(constraints.maxWidth, (height * scale).roundToInt()) {
                // Absolute placement: the RTL layout would otherwise mirror the scaled page off the screen.
                page.placeWithLayer(0, 0) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                    shape = RoundedCornerShape(PageCorner.toPx() / scale)
                    clip = true
                }
            }
        },
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(EXPORT_DENSITY, fontScale = 1f),
            LocalLayoutDirection provides LayoutDirection.Rtl,
        ) {
            ReportPage(
                report,
                Modifier.drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                },
            )
        }
    }
}

/** «aywabayan-2026-12-29»: in letters that every app and file system keeps. */
private fun ProgressReport.fileName(): String = "aywabayan-${LocalDate.fromEpochDays(to)}"

/** In the order of [ProgressSpan], without all of it: a page about years says little. */
private val Spans = listOf(Res.string.wird_week, Res.string.wird_month, Res.string.wird_year)

/** 216 dots to the inch: small text stays sharp on paper, and the file under a megabyte. */
private const val EXPORT_DENSITY = 3f
private val PageCorner = 12.dp
