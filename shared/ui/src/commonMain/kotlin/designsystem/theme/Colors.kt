package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle

/*
 * The colour system follows the Ayah app (com.ayah 7.8.2, res/values/colors.xml and values-night/colors.xml).
 * Material roles are mapped by function, not by Material's tonal rules; mushaf-specific colours live in
 * [AyahColors]. Mapping notes: ayahapp-re/specs/02-chrome-ui.md §1.
 *
 * Secondary text departs from Ayah on purpose: its brown (#8C6B46) read at 4.1:1 on the bars and its translucent grey
 * at 2.6:1 in the dark theme, under WCAG's 4.5:1. #765632 and #9AA0AA pass on every background the app draws them on.
 */

/** Ayah-specific colours that have no Material role. Read them through [AyWaBayanThemeTokens.colors]. */
@Immutable
data class AyahColors(
    /** Accent: icons, checkboxes, selected tabs, current surah badge. */
    val tint: Color,
    val tintHighlight: Color,
    /** Main body text (Compose screens). */
    val text: Color,
    /** Body text of list rows (index, settings) and of marker / page digits. */
    val textLegacy: Color,
    /** Strong titles (e.g. "الفهرس"). */
    val main: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val redText: Color,
    /** Background of grouped lists and bottom sheets. */
    val groupedBackground: Color,
    /** Cards placed on [groupedBackground]. */
    val secondaryGroupedBackground: Color,
    val groupedAccessory: Color,
    val tertiaryBackground: Color,
    val selection: Color,
    val separator: Color,
    val sliderTrack: Color,
    val controlFill: Color,
    val pillBorder: Color,
    val dialogScrim: Color,
    /** Page background, already resolved for the black-background option. */
    val quranBackground: Color,
    /** Top bar. */
    val quranBars: Color,
    /** Bottom bar, audio pill. */
    val quranSecondaryBackground: Color,
    /** Tint of the black-on-transparent line images. */
    val quranText: Color,
    /** Juz / surah names in the page header. */
    val quranHeaderText: Color,
    val quranTint: Color,
    /** The ayah number in its frame. */
    val quranMarkerText: Color,
    /** The page number in its frame and the title of a quarter beside it. */
    val quranFooterText: Color,
    /** Shaded topic sections. */
    val quranSection: Color,
    /** Long-pressed / selected ayah. */
    val quranSelection: Color,
    val tafsirReference: Color,
    val bookmarkRed: BookmarkSwatch,
    val bookmarkYellow: BookmarkSwatch,
    val bookmarkGreen: BookmarkSwatch,
    val bookmarkBlue: BookmarkSwatch,
    val bookmarkOrange: BookmarkSwatch,
    val bookmarkPurple: BookmarkSwatch,
    /**
     * A favorite ayah: its star on the marker and its background. Its own swatch, not one of the six bookmark colours;
     * a bookmark of a close colour still differs by the symbol on its marker.
     */
    val favorite: BookmarkSwatch,
    /** An ayah with a note: the note symbol on its marker and its background. */
    val note: BookmarkSwatch,
    /**
     * The four colours a reader highlights tafsir text with (`AnnotationColor`): [BookmarkSwatch.selection] behind the
     * text, [BookmarkSwatch.icon] for its dot and swatch ring. Body text stays at 7.4:1 or more on each background, a
     * Quran quotation at 4.6:1, and each marker at 3.4:1 on the card.
     */
    val highlightBenefit: BookmarkSwatch,
    val highlightReflection: BookmarkSwatch,
    val highlightQuestion: BookmarkSwatch,
    val highlightReview: BookmarkSwatch,
    /** Whether these are the dark-theme colours (pick `*_night` ornaments). */
    val isDark: Boolean,
    /** Whose frames the page draws; its header and its numbers above go with them. */
    val ornaments: OrnamentStyle = OrnamentStyle.CLASSIC,
)

@Immutable
data class BookmarkSwatch(
    val icon: Color,
    /** Background of a bookmarked ayah on the page. */
    val selection: Color,
)

internal val LightAyahColors =
    AyahColors(
        tint = Color(0xFF007330),
        tintHighlight = Color(0xFFDBEBD3),
        text = Color(0xFF40280D),
        textLegacy = Color(0xFF4D3322),
        main = Color(0xFF000000),
        secondaryText = Color(0xFF765632),
        tertiaryText = Color(0xFFBEA88F),
        redText = Color(0xFFB02125),
        groupedBackground = Color(0xFFF5EFE9),
        secondaryGroupedBackground = Color(0xFFFFFBF7),
        groupedAccessory = Color(0xFFBAA48A),
        tertiaryBackground = Color(0xFFE0D5C8),
        selection = Color(0xFFEDE1D3),
        separator = Color(0xFFD1C0AC),
        sliderTrack = Color(0xFFE4D8CA),
        controlFill = Color(0xFFEFEAE7),
        pillBorder = Color(0xFFD1C0AC),
        dialogScrim = Color(0x52000000),
        quranBackground = Color(0xFFFFF9F2),
        quranBars = Color(0xFFF2E9DD),
        quranSecondaryBackground = Color(0xFFF5EDE4),
        quranText = Color(0xFF000000),
        quranHeaderText = Color(0xFFAD865A),
        quranTint = Color(0xFF885822),
        quranMarkerText = Color(0xFF4D3322),
        quranFooterText = Color(0xFF4D3322),
        quranSection = Color(0xFFF0E4D6),
        quranSelection = Color(0xFFE6D3B3),
        tafsirReference = Color(0xFF007440),
        bookmarkRed = BookmarkSwatch(Color(0xFFC5262A), Color(0xFFFEDFD8)),
        bookmarkYellow = BookmarkSwatch(Color(0xFFD6A219), Color(0xFFFFF1B8)),
        bookmarkGreen = BookmarkSwatch(Color(0xFF439E26), Color(0xFFDBEBD3)),
        bookmarkBlue = BookmarkSwatch(Color(0xFF0085CC), Color(0xFFD5EAF5)),
        bookmarkOrange = BookmarkSwatch(Color(0xFFDB6913), Color(0xFFFFE1BF)),
        bookmarkPurple = BookmarkSwatch(Color(0xFF942297), Color(0xFFF7DFEE)),
        favorite = BookmarkSwatch(Color(0xFFE08A00), Color(0xFFFBEACB)),
        note = BookmarkSwatch(Color(0xFF1F7A8C), Color(0xFFDCEDEF)),
        highlightBenefit = BookmarkSwatch(Color(0xFFA87800), Color(0xFFFBE3A0)),
        highlightReflection = BookmarkSwatch(Color(0xFF3B8A22), Color(0xFFD6EBC8)),
        highlightQuestion = BookmarkSwatch(Color(0xFF1D78B8), Color(0xFFD2E6F5)),
        highlightReview = BookmarkSwatch(Color(0xFFBE3A64), Color(0xFFFADDE4)),
        isDark = false,
    )

internal val DarkAyahColors =
    AyahColors(
        tint = Color(0xFF00B8B8),
        tintHighlight = Color(0xFF223939),
        text = Color(0xFFD7DAE0),
        textLegacy = Color(0xFFD7DAE0),
        main = Color(0xFFFFFFFF),
        secondaryText = Color(0xFF9AA0AA),
        tertiaryText = Color(0xFF5A5E66),
        redText = Color(0xFFFF7376),
        groupedBackground = Color(0xFF19191B),
        secondaryGroupedBackground = Color(0xFF252527),
        groupedAccessory = Color(0xFF606162),
        tertiaryBackground = Color(0xFF39393C),
        selection = Color(0xFF39393C),
        separator = Color(0xFF454547),
        sliderTrack = Color(0xFF3A3A3D),
        controlFill = Color(0xFF3F3E43),
        pillBorder = Color(0xFF010101),
        dialogScrim = Color(0x52000000),
        quranBackground = Color(0xFF19191B),
        quranBars = Color(0xFF272829),
        quranSecondaryBackground = Color(0xFF252527),
        quranText = Color(0xFFDEDFE1),
        quranHeaderText = Color(0xFF717680),
        quranTint = Color(0xFF717680),
        quranMarkerText = Color(0xFFD7DAE0),
        quranFooterText = Color(0xFFD7DAE0),
        quranSection = Color(0xFF29292D),
        quranSelection = Color(0xFF303540),
        tafsirReference = Color(0xFF00B8B8),
        bookmarkRed = BookmarkSwatch(Color(0xFFFF5257), Color(0xFF452F2A)),
        bookmarkYellow = BookmarkSwatch(Color(0xFFFFC600), Color(0xFF433C22)),
        bookmarkGreen = BookmarkSwatch(Color(0xFF62BA46), Color(0xFF203B1E)),
        bookmarkBlue = BookmarkSwatch(Color(0xFF09A8FF), Color(0xFF213845)),
        bookmarkOrange = BookmarkSwatch(Color(0xFFF7821B), Color(0xFF423220)),
        bookmarkPurple = BookmarkSwatch(Color(0xFFA550A6), Color(0xFF422E3E)),
        favorite = BookmarkSwatch(Color(0xFFFFB547), Color(0xFF3F3522)),
        note = BookmarkSwatch(Color(0xFF4FC3D1), Color(0xFF1F3A3E)),
        // The tafsir cards stay #252527 with the black page too, so the black theme takes these as they are.
        highlightBenefit = BookmarkSwatch(Color(0xFFFFC93D), Color(0xFF423719)),
        highlightReflection = BookmarkSwatch(Color(0xFF6CC04F), Color(0xFF233F27)),
        highlightQuestion = BookmarkSwatch(Color(0xFF5CB8FF), Color(0xFF1E3A50)),
        highlightReview = BookmarkSwatch(Color(0xFFFF86AA), Color(0xFF4C2534)),
        isDark = true,
    )

/** [DarkAyahColors] with the pure-black page background option. Only the page changes; chrome stays grey. */
internal val BlackAyahColors = DarkAyahColors.copy(quranBackground = Color(0xFF010101))

/** [LightAyahColors] with the white page background option. Only the page changes; chrome stays cream. */
internal val WhiteAyahColors = LightAyahColors.copy(quranBackground = Color.White)

/** The colours of the page with the frames of one «السمة», on each of its four backgrounds. */
internal class OrnamentColors(
    val light: AyahColors,
    val white: AyahColors,
    val dark: AyahColors,
    val black: AyahColors,
)

internal val ClassicOrnamentColors = OrnamentColors(LightAyahColors, WhiteAyahColors, DarkAyahColors, BlackAyahColors)

/**
 * The colours of the page with painted frames. Only what is written beside and in the frames changes with them: the
 * [header] beside the page's top edge, the ayah's number ([marker]) and the page's ([footer]).
 */
private fun ornamentColors(
    style: OrnamentStyle,
    header: Color,
    marker: Color,
    footer: Color,
    nightHeader: Color,
    nightFooter: Color,
): OrnamentColors {
    val light =
        LightAyahColors.copy(
            quranHeaderText = header,
            quranMarkerText = marker,
            quranFooterText = footer,
            ornaments = style,
        )
    val dark = DarkAyahColors.copy(quranHeaderText = nightHeader, quranFooterText = nightFooter, ornaments = style)
    return OrnamentColors(
        light = light,
        white = light.copy(quranBackground = WhiteAyahColors.quranBackground),
        dark = dark,
        black = dark.copy(quranBackground = BlackAyahColors.quranBackground),
    )
}

/** «السمة الخضراء» */
internal val GreenOrnamentColors =
    ornamentColors(
        OrnamentStyle.GREEN,
        header = Color(0xFF567A66),
        marker = Color(0xFF24312A),
        footer = Color(0xFF3F5C4B),
        nightHeader = Color(0xFF7F9A8A),
        nightFooter = Color(0xFF9DB3A5),
    )

/** «السمة الزرقاء» */
internal val BlueOrnamentColors =
    ornamentColors(
        OrnamentStyle.BLUE,
        header = Color(0xFF3A6E85),
        marker = Color(0xFF12303E),
        footer = Color(0xFF2B5A70),
        nightHeader = Color(0xFF7E9BA8),
        nightFooter = Color(0xFFA3BAC6),
    )

/** «السمة البنفسجية» */
internal val PurpleOrnamentColors =
    ornamentColors(
        OrnamentStyle.PURPLE,
        header = Color(0xFF6D578A),
        marker = Color(0xFF312441),
        footer = Color(0xFF584573),
        nightHeader = Color(0xFF9D92AF),
        nightFooter = Color(0xFFBAB1C7),
    )

/** «السمة الزهرية» */
internal val PinkOrnamentColors =
    ornamentColors(
        OrnamentStyle.PINK,
        header = Color(0xFF894E65),
        marker = Color(0xFF401F2C),
        footer = Color(0xFF723B51),
        nightHeader = Color(0xFFAE8E9A),
        nightFooter = Color(0xFFC7AEB7),
    )

/** «السمة الحمراء» */
internal val RedOrnamentColors =
    ornamentColors(
        OrnamentStyle.RED,
        header = Color(0xFF944A48),
        marker = Color(0xFF42201F),
        footer = Color(0xFF7C3836),
        nightHeader = Color(0xFFB58D8A),
        nightFooter = Color(0xFFCDADAB),
    )

internal val LightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF007330),
        onPrimary = Color(0xFFFEF9F1),
        primaryContainer = Color(0xFFDBEBD3),
        onPrimaryContainer = Color(0xFF007330),
        secondary = Color(0xFF885822),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE6D3B3),
        onSecondaryContainer = Color(0xFF40280D),
        tertiary = Color(0xFFCF6A2B),
        onTertiary = Color(0xFFFFFFFF),
        // Left to Material, these were its baseline pink, which menus and the weak-spots card picked up.
        tertiaryContainer = Color(0xFFFFE1BF),
        onTertiaryContainer = Color(0xFF6E3A0C),
        background = Color(0xFFFEF9F1),
        onBackground = Color(0xFF40280D),
        surface = Color(0xFFFEF9F1),
        onSurface = Color(0xFF40280D),
        surfaceVariant = Color(0xFFE0D5C8),
        onSurfaceVariant = Color(0xFF765632),
        surfaceTint = Color.Transparent,
        surfaceBright = Color(0xFFFFF9F2),
        surfaceDim = Color(0xFFE4D8CA),
        surfaceContainerLowest = Color(0xFFFFFBF7),
        surfaceContainerLow = Color(0xFFF7F0E6),
        surfaceContainer = Color(0xFFF5EFE9),
        surfaceContainerHigh = Color(0xFFF5EDE4),
        surfaceContainerHighest = Color(0xFFF2E9DD),
        inverseSurface = Color(0xFF000000),
        inverseOnSurface = Color(0xFFFFFFFF),
        inversePrimary = Color(0xFF00B8B8),
        outline = Color(0xFFBAA48A),
        outlineVariant = Color(0xFFD1C0AC),
        error = Color(0xFFB02125),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFEDFD8),
        onErrorContainer = Color(0xFFB02125),
        scrim = Color(0xFF000000),
    )

internal val DarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF00B8B8),
        onPrimary = Color(0xFF1B1B1D),
        primaryContainer = Color(0xFF223939),
        onPrimaryContainer = Color(0xFF00B8B8),
        secondary = Color(0xFF717680),
        onSecondary = Color(0xFF000000),
        secondaryContainer = Color(0xFF303540),
        onSecondaryContainer = Color(0xFFD7DAE0),
        tertiary = Color(0xFFF4A271),
        onTertiary = Color(0xFF000000),
        tertiaryContainer = Color(0xFF423220),
        onTertiaryContainer = Color(0xFFF4A271),
        background = Color(0xFF1B1B1D),
        onBackground = Color(0xFFD7DAE0),
        surface = Color(0xFF1B1B1D),
        onSurface = Color(0xFFD7DAE0),
        surfaceVariant = Color(0xFF39393C),
        onSurfaceVariant = Color(0xFF9AA0AA),
        surfaceTint = Color.Transparent,
        surfaceBright = Color(0xFF19191B),
        surfaceDim = Color(0xFF3A3A3D),
        surfaceContainerLowest = Color(0xFF252527),
        surfaceContainerLow = Color(0xFF242426),
        surfaceContainer = Color(0xFF19191B),
        surfaceContainerHigh = Color(0xFF252527),
        surfaceContainerHighest = Color(0xFF272829),
        inverseSurface = Color(0xFFFFFFFF),
        inverseOnSurface = Color(0xFF000000),
        inversePrimary = Color(0xFF007330),
        outline = Color(0xFF606162),
        outlineVariant = Color(0xFF454547),
        error = Color(0xFFFF7376),
        onError = Color(0xFF000000),
        errorContainer = Color(0xFF452F2A),
        onErrorContainer = Color(0xFFFF7376),
        scrim = Color(0xFF000000),
    )

internal val LocalAyahColors = staticCompositionLocalOf { LightAyahColors }

/** The swatch of a bookmark [color]: its icon colour (also the marker tint) and its page highlight. */
internal fun AyahColors.bookmark(color: BookmarkColor): BookmarkSwatch =
    when (color) {
        BookmarkColor.RED -> bookmarkRed
        BookmarkColor.YELLOW -> bookmarkYellow
        BookmarkColor.GREEN -> bookmarkGreen
        BookmarkColor.BLUE -> bookmarkBlue
        BookmarkColor.ORANGE -> bookmarkOrange
        BookmarkColor.PURPLE -> bookmarkPurple
    }

/** The swatch of a highlight [color]: its background behind the text and its marker colour. */
internal fun AyahColors.highlight(color: AnnotationColor): BookmarkSwatch =
    when (color) {
        AnnotationColor.Benefit -> highlightBenefit
        AnnotationColor.Reflection -> highlightReflection
        AnnotationColor.Question -> highlightQuestion
        AnnotationColor.Review -> highlightReview
    }
