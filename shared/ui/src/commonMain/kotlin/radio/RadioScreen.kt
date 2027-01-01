package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.radio.RadioSection
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.listening.SceneButton
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.radio_favorites
import com.haithamassoli.aywabayan.ui.resources.radio_open_player
import com.haithamassoli.aywabayan.ui.resources.radio_search
import com.haithamassoli.aywabayan.ui.resources.radio_source
import com.haithamassoli.aywabayan.ui.resources.radio_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * «الإذاعة»: what was heard last with its button, and the sections under it. One press plays, one more chooses among
 * all there is.
 */
@Composable
internal fun RadioScreen(doors: RadioDoors) {
    val controller = koinInject<RadioController>()
    val state by controller.state.collectAsStateWithLifecycle()
    RadioScene(RadioInk) {
        val sideways = LocalWindowShape.current.sideways
        val grid = rememberLazyGridState()
        // Not before it is known what was heard last: another name would flash up first.
        val last =
            @Composable { modifier: Modifier ->
                if (state.ready) LastHeard(state, { doors.toggle(state, controller) }, doors.player, modifier)
            }
        RadioFrame(
            head = {
                RadioHeader(stringResource(Res.string.radio_title), doors.back) {
                    SceneButton(Res.drawable.ic_search, Res.string.radio_search, { doors.list(RadioListing.Search) })
                    SceneButton(
                        Res.drawable.ic_star,
                        Res.string.radio_favorites,
                        { doors.list(RadioListing.Favorites) },
                    )
                }
            },
            // Upright it goes away with the sections as they scroll.
            foot = last.takeIf { sideways },
        ) {
            LazyVerticalGrid(
                GridCells.Adaptive(CardWidth),
                Modifier.fillMaxSize(),
                grid,
                contentPadding = sceneFloor().add(WindowInsets(top = 4.dp, bottom = 16.dp)).asPaddingValues(),
                horizontalArrangement = Arrangement.spacedBy(CardGap),
                verticalArrangement = Arrangement.spacedBy(CardGap),
            ) {
                if (!sideways) item(key = "last", span = { GridItemSpan(maxLineSpan) }) { last(Modifier) }
                items(RadioSection.entries, key = { it.name }, contentType = { "section" }) { section ->
                    SectionCard(section) { doors.list(RadioListing.Section(section)) }
                }
                item(key = "source", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(Res.string.radio_source),
                        Modifier.padding(top = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** The station heard last, or the Saudi one before any, large enough to start without looking for it. */
@Composable
private fun LastHeard(
    state: RadioState,
    toggle: () -> Unit,
    open: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = state.program.section.palette
    val player = stringResource(Res.string.radio_open_player)
    Surface(
        onClick = open,
        modifier = modifier.fillMaxWidth().semantics { onClick(player, null) },
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = palette.mid,
        contentColor = Pearl,
    ) {
        Row(
            Modifier.heightIn(min = HeroHeight).padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioWords(state, Modifier.weight(1f), large = true)
            RadioPlayButton(state, palette, HeroButton, toggle)
        }
    }
}

/** A section in its own colour, with its sign in a shape of its own. */
@Composable
private fun SectionCard(
    section: RadioSection,
    open: () -> Unit,
) {
    val palette = section.palette
    Button(
        onClick = open,
        shapes = ButtonShapes(RoundedCornerShape(CardCorner), RoundedCornerShape(PressedCorner)),
        modifier = Modifier.heightIn(min = CardHeight),
        colors = ButtonDefaults.buttonColors(palette.mid, Pearl),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(BadgeSize).background(palette.accent, section.shape.toShape()), Alignment.Center) {
                Icon(painterResource(section.icon), null, Modifier.size(22.dp), tint = palette.base)
            }
            Column {
                Text(stringResource(section.label), style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    section.note(),
                    color = Pearl.copy(alpha = SECOND_LINE),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private val RadioSection.shape: RoundedPolygon
    get() =
        when (this) {
            RadioSection.MIX -> MaterialShapes.Cookie9Sided
            RadioSection.RECITERS -> MaterialShapes.Cookie4Sided
            RadioSection.TAFSIR -> MaterialShapes.Arch
            RadioSection.SUNNAH -> MaterialShapes.Flower
            RadioSection.ADHKAR -> MaterialShapes.Sunny
            RadioSection.FATWAS -> MaterialShapes.Pentagon
            RadioSection.TABARI -> MaterialShapes.Cookie6Sided
            RadioSection.CHANNELS -> MaterialShapes.Square
            RadioSection.VIDEOS -> MaterialShapes.Clover4Leaf
            RadioSection.TRANSLATIONS -> MaterialShapes.Circle
        }

private val CardWidth = 152.dp
private val CardHeight = 116.dp
private val CardGap = 10.dp
private val CardCorner = 28.dp
private val PressedCorner = 16.dp
private val BadgeSize = 44.dp
private val HeroHeight = 128.dp
private val HeroButton = 84.dp
