package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/*
 * The white, the cream and the black background. Each colours the whole app, not the page alone: a white page under
 * cream bars and cream settings looked like a mistake.
 *
 * They change the surfaces and the lines between them, and leave the text, the accent and whatever carries a meaning to
 * the theme. The surfaces are not all white, or all black: cards would lose their edges. On white the grouped screens
 * are a light grey under white cards; on black the cards, the menus and the dialogs are each a step lighter than the
 * screen behind them. Where a bar or a sheet does have the page's own colour, a thin line ([edge]) sets it apart, as a
 * shadow cannot be seen on black.
 *
 * In a «السمة» that colours the app the greys keep a hint of its hue, at the tone of the neutral ones beside them. The
 * web has the same values in apps/web/src/reader/ornaments/papers.css.
 */

/** The surfaces of the app on one background, named for what lies on them. */
internal class Surfaces(
    /** The page of the mushaf and the screens without cards. */
    val paper: Color,
    /** Cards, on [grouped]. */
    val card: Color,
    /** Behind grouped lists and in the sheets. */
    val grouped: Color,
    val dialog: Color,
    val menu: Color,
    /** Cards that lie on the page itself. */
    val high: Color,
    /** The bars of the reader. */
    val bars: Color,
    val track: Color,
    /** A resting badge or button. */
    val fill: Color,
    /** What is chosen in a list. */
    val selection: Color,
    /** A resting control on [grouped]. */
    val control: Color,
    /** The track of a resting switch, on a [card]. */
    val highest: Color,
    /** The shaded topics of a page. */
    val section: Color,
    val separator: Color,
    /** The outline of a control. */
    val accessory: Color,
    /** Around what floats over the page in the page's own colour. */
    val edge: Color,
)

private fun white(
    grouped: Color,
    fill: Color,
    track: Color,
    separator: Color,
    accessory: Color,
) = Surfaces(
    paper = Color.White,
    card = Color.White,
    grouped = grouped,
    dialog = grouped,
    menu = Color.White,
    high = grouped,
    bars = Color.White,
    track = track,
    fill = fill,
    selection = fill,
    control = fill,
    highest = fill,
    section = fill,
    separator = separator,
    accessory = accessory,
    edge = separator,
)

private val Black = Color(0xFF010101)

/** What a «السمة» lays on black: each a step lighter than the one before it. */
internal class BlackShades(
    val card: Color,
    val high: Color,
    val fill: Color,
    val separator: Color,
) {
    /** The black background over [night], which keeps its outlines and its shaded topics: they stand out as they are. */
    fun over(night: AyahColors) =
        Surfaces(
            paper = Black,
            card = card,
            grouped = Black,
            dialog = high,
            menu = high,
            high = high,
            bars = Black,
            track = separator,
            fill = fill,
            selection = fill,
            control = fill,
            highest = fill,
            section = night.quranSection,
            separator = separator,
            accessory = night.groupedAccessory,
            edge = separator,
        )
}

/** The cream theme's own surfaces, for a «السمة» that has others. */
internal val CreamSurfaces =
    Surfaces(
        paper = LightAyahColors.quranBackground,
        card = LightAyahColors.secondaryGroupedBackground,
        grouped = LightAyahColors.groupedBackground,
        dialog = LightAyahColors.dialogBackground,
        menu = LightColors.surfaceContainerLow,
        high = LightAyahColors.quranSecondaryBackground,
        bars = LightAyahColors.quranBars,
        track = LightAyahColors.sliderTrack,
        fill = LightAyahColors.tertiaryBackground,
        selection = LightAyahColors.selection,
        control = LightAyahColors.controlFill,
        highest = LightColors.surfaceContainerHighest,
        section = LightAyahColors.quranSection,
        separator = LightAyahColors.separator,
        accessory = LightAyahColors.groupedAccessory,
        edge = LightAyahColors.edge,
    )

internal val NeutralWhite =
    white(
        grouped = Color(0xFFF5F5F5),
        fill = Color(0xFFE8E8E8),
        track = Color(0xFFDDDDDD),
        separator = Color(0xFFD0D0D0),
        accessory = Color(0xFFA3A3A3),
    )

internal val BlueWhite =
    white(
        grouped = Color(0xFFF2F5F8),
        fill = Color(0xFFE4E9ED),
        track = Color(0xFFD9DEE2),
        separator = Color(0xFFCCD1D5),
        accessory = Color(0xFFA0A4A7),
    )

internal val LapisWhite =
    white(
        grouped = Color(0xFFF7F5F1),
        fill = Color(0xFFEBE8E2),
        track = Color(0xFFE0DCD7),
        separator = Color(0xFFD3D0CB),
        accessory = Color(0xFFA6A39E),
    )

internal val PurpleWhite =
    white(
        grouped = Color(0xFFF5F5F8),
        fill = Color(0xFFE9E7EC),
        track = Color(0xFFDEDCE1),
        separator = Color(0xFFD1CFD4),
        accessory = Color(0xFFA4A2A7),
    )

internal val PinkWhite =
    white(
        grouped = Color(0xFFF9F4F5),
        fill = Color(0xFFEDE6E8),
        track = Color(0xFFE2DBDD),
        separator = Color(0xFFD5CED0),
        accessory = Color(0xFFA8A1A3),
    )

internal val RedWhite =
    white(
        grouped = Color(0xFFF9F4F2),
        fill = Color(0xFFEDE7E4),
        track = Color(0xFFE2DCD9),
        separator = Color(0xFFD5CFCC),
        accessory = Color(0xFFA8A29F),
    )

internal val OnyxWhite =
    white(
        grouped = Color(0xFFF7F4F0),
        fill = Color(0xFFEBE8E2),
        track = Color(0xFFE0DCD7),
        separator = Color(0xFFD3D0CB),
        accessory = Color(0xFFA6A39E),
    )

internal val TurquoiseWhite =
    white(
        grouped = Color(0xFFF0F6F5),
        fill = Color(0xFFE2EAE9),
        track = Color(0xFFD7DEDD),
        separator = Color(0xFFCBD2D1),
        accessory = Color(0xFF9EA4A4),
    )

internal val NeutralBlack =
    BlackShades(
        card = Color(0xFF161618),
        high = Color(0xFF1F1F22),
        fill = Color(0xFF2C2C2F),
        separator = Color(0xFF3A3A3D),
    )

internal val BlueBlack =
    BlackShades(
        card = Color(0xFF13171A),
        high = Color(0xFF1C2023),
        fill = Color(0xFF292D30),
        separator = Color(0xFF363B3E),
    )

internal val LapisBlack =
    BlackShades(
        card = Color(0xFF14161E),
        high = Color(0xFF1C1F28),
        fill = Color(0xFF292C38),
        separator = Color(0xFF373945),
    )

internal val PurpleBlack =
    BlackShades(
        card = Color(0xFF171619),
        high = Color(0xFF201F23),
        fill = Color(0xFF2D2C30),
        separator = Color(0xFF3B3A3E),
    )

internal val PinkBlack =
    BlackShades(
        card = Color(0xFF1A1516),
        high = Color(0xFF241E1F),
        fill = Color(0xFF312B2C),
        separator = Color(0xFF3F393A),
    )

internal val RedBlack =
    BlackShades(
        card = Color(0xFF1A1513),
        high = Color(0xFF231E1C),
        fill = Color(0xFF302B29),
        separator = Color(0xFF3F3937),
    )

internal val OnyxBlack =
    BlackShades(
        card = Color(0xFF181614),
        high = Color(0xFF201F1C),
        fill = Color(0xFF2E2C29),
        separator = Color(0xFF3C3936),
    )

internal val TurquoiseBlack =
    BlackShades(
        card = Color(0xFF121717),
        high = Color(0xFF1B201F),
        fill = Color(0xFF272D2C),
        separator = Color(0xFF343B3A),
    )

internal fun AyahColors.on(surfaces: Surfaces): AyahColors =
    copy(
        groupedBackground = surfaces.grouped,
        secondaryGroupedBackground = surfaces.card,
        dialogBackground = surfaces.dialog,
        groupedAccessory = surfaces.accessory,
        tertiaryBackground = surfaces.fill,
        selection = surfaces.selection,
        separator = surfaces.separator,
        sliderTrack = surfaces.track,
        controlFill = surfaces.control,
        pillBorder = surfaces.separator,
        quranBackground = surfaces.paper,
        quranBars = surfaces.bars,
        quranSecondaryBackground = surfaces.high,
        quranSection = surfaces.section,
        edge = surfaces.edge,
    )

internal fun ColorScheme.on(surfaces: Surfaces): ColorScheme =
    copy(
        background = surfaces.paper,
        surface = surfaces.paper,
        surfaceVariant = surfaces.fill,
        outline = surfaces.accessory,
        outlineVariant = surfaces.separator,
        surfaceBright = surfaces.paper,
        surfaceDim = surfaces.track,
        surfaceContainerLowest = surfaces.card,
        surfaceContainerLow = surfaces.menu,
        surfaceContainer = surfaces.grouped,
        surfaceContainerHigh = surfaces.high,
        surfaceContainerHighest = surfaces.highest,
    )
