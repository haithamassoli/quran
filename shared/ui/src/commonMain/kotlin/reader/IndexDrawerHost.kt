package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.awaitFullyDrawn
import com.haithamassoli.aywabayan.ui.designsystem.components.BesidePageScrim
import com.haithamassoli.aywabayan.ui.designsystem.edged
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlin.time.Duration.Companion.milliseconds

/**
 * Ayah's index drawer container: it slides in from the right edge because it belongs to the right-to-left mushaf,
 * flat, over a scrim. Its edge towards the page keeps Material's large rounded corners (Ayah's drawer is square) in
 * line with the soft shapes of the rest of the app.
 *
 * Its width and scrim follow the window ([indexDrawerWidth], [indexDrawerScrim]). On one pane it is
 * `min(screen width − 32 dp, 500 dp)` wide on a 60 % black scrim, as in Ayah. On a window of two panes (an open
 * folding phone, a tablet or a phone on its side) it is the right pane: it ends at the spine, so its rounded edge
 * lies on the fold and nothing of it crosses it, and its scrim is light, so the page in the left pane stays
 * readable beside the index. A tap on that page still closes the drawer.
 *
 * The sheet adds no window insets: [drawerContent] pads itself for the status and navigation bars.
 *
 * The sheet stands beside the page from the first frame, but empty: its lists are as much to compose as the reader's own
 * controls, and the page would wait for them. They fill it once the page is there ([DrawerState.awaitUse]) and stay.
 *
 * Material's drawer opens from the start edge, so it runs in a right-to-left layout and hands the ambient
 * direction back to [drawerContent] and [content].
 *
 * @param gesturesEnabled edge swipes open the drawer only while the bars are shown, as in Ayah.
 */
@Composable
internal fun IndexDrawerHost(
    drawerState: DrawerState,
    gesturesEnabled: Boolean,
    drawerContent: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val ambientDirection = LocalLayoutDirection.current
    val ambientMotion = MaterialTheme.motionScheme
    val shape = LocalWindowShape.current
    // Material takes the drawer's springs from the theme and offers no other way to set them; the drawer's content
    // and the page get the app's own back.
    val ambient: @Composable (@Composable () -> Unit) -> Unit = { inner ->
        MaterialTheme(motionScheme = ambientMotion) {
            CompositionLocalProvider(LocalLayoutDirection provides ambientDirection, content = inner)
        }
    }
    var used by remember(drawerState) { mutableStateOf(false) }
    LaunchedEffect(drawerState) {
        drawerState.awaitUse()
        used = true
    }
    BoxWithConstraints {
        val drawerWidth = indexDrawerWidth(shape, maxWidth)
        MaterialTheme(motionScheme = IndexDrawerMotion) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = gesturesEnabled,
                    scrimColor = indexDrawerScrim(shape),
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerState = drawerState,
                            modifier = Modifier.width(drawerWidth).edged(DrawerDefaults.shape),
                            drawerContainerColor = colors.groupedBackground,
                            drawerTonalElevation = 0.dp,
                            // The index content pads itself so that its top band and bottom bar run behind the bars.
                            windowInsets = WindowInsets(0),
                        ) {
                            // The target too, which is known a frame earlier: the menu button opens a filled drawer.
                            if (used || drawerState.targetValue == DrawerValue.Open) ambient(drawerContent)
                        }
                    },
                ) { ambient(content) }
            }
        }
    }
}

/**
 * Returns when the drawer has to have its content: as soon as it leaves its closed place, by its edge or the menu
 * button, and otherwise shortly after the page is drawn, when nothing moves. Not at the first opening alone: the list
 * would be composed in the middle of the slide.
 */
private suspend fun DrawerState.awaitUse() {
    val moved =
        flow {
            val offsets = snapshotFlow { currentOffset }.filterNot { it.isNaN() }
            val closed = offsets.first()
            emit(offsets.first { it != closed })
        }
    val pageDrawn =
        flow {
            awaitFullyDrawn()
            delay(AFTER_PAGE)
            emit(currentOffset)
        }
    merge(moved, pageDrawn).first()
}

/**
 * How long after the page the drawer is filled. Long enough for the screen the reader comes back from to have faded, and
 * well before the bars that greet them slide away (a second after the page).
 */
private val AFTER_PAGE = 300.milliseconds

/**
 * The drawer's motion: Material's standard spatial spring, which ends within a pixel of its place.
 *
 * While the drawer moves, Material gives it every touch at once, so a tap on a surah or a scroll of the list is lost
 * until its spring is at rest. The app's expressive spring is in place after a fifth of a second but then overshoots
 * and creeps through hundredths of a pixel: on an iPhone 11 it came to rest after 785 ms, this one after 350. A drawer
 * pulled in by its edge does not use this spring: the drag state keeps the fling and the tween it was made with.
 */
internal object IndexDrawerMotion : MotionScheme by MotionScheme.expressive() {
    private val slide = spring(dampingRatio = 0.9f, stiffness = 700f, visibilityThreshold = 1f)

    // Material moves the drawer by its offset in pixels, a Float, and asks for nothing else from this spring.
    @Suppress("UNCHECKED_CAST")
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = slide as FiniteAnimationSpec<T>
}

/**
 * The drawer's width in a host [available] wide that fills the window from its right edge. On two panes it runs from
 * the right edge to the spine, or to the right side of the hinge when the fold is a band: the reader and the drawer
 * fill the window edge to edge, so the window's coordinates are the host's.
 */
internal fun indexDrawerWidth(
    shape: WindowShape,
    available: Dp,
): Dp {
    val panes = shape.panes ?: return minOf(available - PhoneDrawerMargin, PhoneDrawerMaxWidth)
    return (shape.size.width - panes.rightStart).coerceIn(0.dp, available)
}

/**
 * The scrim under the drawer. Ayah's dark one on one pane, where the drawer hides most of the page anyway. On two
 * panes it lies on the page the reader keeps reading beside the index: light enough to read through, still enough
 * to say that a tap there closes the drawer.
 */
internal fun indexDrawerScrim(shape: WindowShape): Color =
    if (shape.twoPanes) BesidePageScrim else Color.Black.copy(alpha = PHONE_SCRIM_ALPHA)

private val PhoneDrawerMargin = 32.dp
private val PhoneDrawerMaxWidth = 500.dp
private const val PHONE_SCRIM_ALPHA = 0.6f
