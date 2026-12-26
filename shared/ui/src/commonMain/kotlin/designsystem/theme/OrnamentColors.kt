package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle

/*
 * «السمة». The brown and the green one leave the app its own colours (Colors.kt) and change only the frames of the page
 * and what is written beside them. The others colour the whole app: the Material scheme, which every Material 3
 * Expressive component reads its colours from, and the app's own tokens together.
 *
 * Each colour of theirs keeps the tone (CIE L*, as in Material's tonal palettes) of the cream and the charcoal theme in
 * the same role, and only its hue and chroma change. Contrast follows from tone, so the text, the surfaces and the
 * controls stand apart as they do there, and a page is as calm to read. The exceptions: accents by night are at
 * Material's tone for dark schemes, lighter than the teal, as these hues look dull at its tone, and the secondary ones
 * with them; by day the red and the lapis accent, the tertiary ones and what is written on an accent's container are darker, to be
 * told from the error, from the accent and from the container; the black and gold one has its own, said beside it.
 * ThemeModeColorsTest holds the pairs the app draws to WCAG's ratios.
 *
 * What carries a meaning stays the same in every theme: the bookmarks, the favorites and notes, the highlights of the
 * tafsir and the tajweed rules. The listening screen wears the colours of its surah (ListeningSheetTheme.kt).
 *
 * These are the light and the dark background; the white, the cream and the black one are in Surfaces.kt.
 *
 * The web has the same values in apps/web/src/reader/ornaments/themes.css.
 */

/** The app's own [tokens] and the Material [scheme] that goes with them. */
internal class AppColors(
    val tokens: AyahColors,
    val scheme: ColorScheme,
)

private fun AppColors.on(surfaces: Surfaces) = AppColors(tokens.on(surfaces), scheme.on(surfaces))

/** What one «السمة» colours the app with, on each background (Surfaces.kt); [cream] is [light] in green and brown. */
internal class OrnamentColors(
    val light: AppColors,
    val white: AppColors,
    val cream: AppColors,
    val dark: AppColors,
    val black: AppColors,
)

/** What is written beside and in the frames of the page: its [header], the ayah's number ([marker]) and the page's. */
private class FrameInks(
    val header: Color,
    val marker: Color,
    val footer: Color,
)

/** The colours of one theme by day or by night, named for what they do. */
private class ThemeShades(
    /** Icons, filled buttons, what is chosen. */
    val accent: Color,
    val onAccent: Color,
    /** The tonal fill of a chosen or a quiet button. */
    val accentContainer: Color,
    val onAccentContainer: Color,
    val secondary: Color,
    /** A selected ayah or passage; apart from the pale fill of every bookmark. */
    val selection: Color,
    val onSelection: Color,
    /** Set apart from [accent]: the weak spots, the second part of the storage bar. */
    val tertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val text: Color,
    val secondaryText: Color,
    /** What is disabled or a hint. */
    val tertiaryText: Color,
    /** The outline of a control. */
    val accessory: Color,
    val separator: Color,
    /** The page of the mushaf and the screens without cards. */
    val paper: Color,
    /** Cards, on [grouped]. */
    val card: Color,
    val low: Color,
    /** Behind grouped lists and in the sheets. */
    val grouped: Color,
    val high: Color,
    /** The bars of the reader. */
    val bars: Color,
    val track: Color,
    /** A resting badge or button. */
    val fill: Color,
    /** The shaded topics of a page. */
    val section: Color,
    val error: Color,
)

internal fun ornamentColors(style: OrnamentStyle): OrnamentColors =
    when (style) {
        OrnamentStyle.CLASSIC -> ClassicOrnamentColors
        OrnamentStyle.GREEN -> GreenOrnamentColors
        OrnamentStyle.BLUE -> BlueOrnamentColors
        OrnamentStyle.LAPIS -> LapisOrnamentColors
        OrnamentStyle.PURPLE -> PurpleOrnamentColors
        OrnamentStyle.PINK -> PinkOrnamentColors
        OrnamentStyle.RED -> RedOrnamentColors
        OrnamentStyle.ONYX -> OnyxOrnamentColors
        OrnamentStyle.TURQUOISE -> TurquoiseOrnamentColors
    }

private val BlueDay =
    ThemeShades(
        accent = Color(0xFF006398),
        onAccent = Color(0xFFFAFCFF),
        accentContainer = Color(0xFFCBE8FF),
        onAccentContainer = Color(0xFF004B74),
        secondary = Color(0xFF426681),
        selection = Color(0xFFBCD9F0),
        onSelection = Color(0xFF133044),
        tertiary = Color(0xFF6966A7),
        tertiaryContainer = Color(0xFFE1E2FF),
        onTertiaryContainer = Color(0xFF444171),
        text = Color(0xFF212E3B),
        secondaryText = Color(0xFF4A5E72),
        tertiaryText = Color(0xFF98A8B7),
        accessory = Color(0xFF93A2B2),
        separator = Color(0xFFB7C4D2),
        paper = Color(0xFFF6FAFE),
        card = Color(0xFFF9FCFF),
        low = Color(0xFFEDF3F9),
        grouped = Color(0xFFEBF1F7),
        high = Color(0xFFE8EFF6),
        bars = Color(0xFFE2EBF3),
        track = Color(0xFFD0DBE6),
        fill = Color(0xFFCDD8E3),
        section = Color(0xFFDCE3EA),
        error = Color(0xFFB02125),
    )

private val BlueNight =
    ThemeShades(
        accent = Color(0xFF8FC7F3),
        onAccent = Color(0xFF102635),
        accentContainer = Color(0xFF253E51),
        onAccentContainer = Color(0xFFC0E1FB),
        secondary = Color(0xFF8BA1B2),
        selection = Color(0xFF223E53),
        onSelection = Color(0xFFDDE3E9),
        tertiary = Color(0xFFBCBBFB),
        tertiaryContainer = Color(0xFF393953),
        onTertiaryContainer = Color(0xFFD3D4FF),
        text = Color(0xFFD7DCE2),
        secondaryText = Color(0xFF9EA7B0),
        tertiaryText = Color(0xFF5D646B),
        accessory = Color(0xFF5E646A),
        separator = Color(0xFF41474D),
        paper = Color(0xFF16191D),
        card = Color(0xFF21262A),
        low = Color(0xFF202529),
        grouped = Color(0xFF16191D),
        high = Color(0xFF21262A),
        bars = Color(0xFF24282D),
        track = Color(0xFF343B41),
        fill = Color(0xFF343A41),
        section = Color(0xFF252B30),
        error = Color(0xFFFF7376),
    )

// The lapis and gold of illuminated mushafs, which trade places: by day gold is too pale to read on a page, so lapis is
// the accent and gold stays in the frames and the headers; by night gold is the accent, on navy. The page by day is the
// app's own cream. What marks an ayah is lapis at both times: in gold it would read as a favorite or as the ayah of a
// yellow bookmark.
private val LapisDay =
    ThemeShades(
        accent = Color(0xFF204E96),
        onAccent = Color(0xFFFFFCF7),
        accentContainer = Color(0xFFDCE1FC),
        onAccentContainer = Color(0xFF0A3F7F),
        secondary = Color(0xFF7E5D28),
        selection = Color(0xFFCAD4F4),
        onSelection = Color(0xFF202B48),
        tertiary = Color(0xFF8E621B),
        tertiaryContainer = Color(0xFFF9DFB5),
        onTertiaryContainer = Color(0xFF5F3E0A),
        text = Color(0xFF232B44),
        secondaryText = Color(0xFF545B75),
        tertiaryText = Color(0xFFA2A5B7),
        accessory = Color(0xFFBAA48A),
        separator = Color(0xFFD1C0AC),
        paper = Color(0xFFFFF9F2),
        card = Color(0xFFFFFBF7),
        low = Color(0xFFF7F0E6),
        grouped = Color(0xFFF5EFE9),
        high = Color(0xFFF5EDE4),
        bars = Color(0xFFF2E9DD),
        track = Color(0xFFE4D8CA),
        fill = Color(0xFFE0D5C8),
        section = Color(0xFFF0E4D6),
        error = Color(0xFFB02125),
    )

private val LapisNight =
    ThemeShades(
        accent = Color(0xFFE2C289),
        onAccent = Color(0xFF1D2336),
        accentContainer = Color(0xFF273B62),
        onAccentContainer = Color(0xFFF1DAAF),
        secondary = Color(0xFFB19B77),
        selection = Color(0xFF1E3C69),
        onSelection = Color(0xFFE1E2EA),
        tertiary = Color(0xFFAFC1ED),
        tertiaryContainer = Color(0xFF353D56),
        onTertiaryContainer = Color(0xFFCDD7F1),
        text = Color(0xFFDADBE3),
        secondaryText = Color(0xFFA6A9B8),
        tertiaryText = Color(0xFF606370),
        accessory = Color(0xFF606370),
        separator = Color(0xFF434656),
        paper = Color(0xFF141826),
        card = Color(0xFF202536),
        low = Color(0xFF1F2334),
        grouped = Color(0xFF141826),
        high = Color(0xFF202536),
        bars = Color(0xFF222739),
        track = Color(0xFF353A4C),
        fill = Color(0xFF34384A),
        section = Color(0xFF252A3C),
        error = Color(0xFFFF7376),
    )

private val PurpleDay =
    ThemeShades(
        accent = Color(0xFF6E4E9E),
        onAccent = Color(0xFFFDFCFF),
        accentContainer = Color(0xFFE9DFFF),
        onAccentContainer = Color(0xFF563683),
        secondary = Color(0xFF695C81),
        selection = Color(0xFFDBD0F0),
        onSelection = Color(0xFF322844),
        tertiary = Color(0xFF9C5779),
        tertiaryContainer = Color(0xFFFFDAEA),
        onTertiaryContainer = Color(0xFF693650),
        text = Color(0xFF302B3A),
        secondaryText = Color(0xFF605871),
        tertiaryText = Color(0xFFA9A3B6),
        accessory = Color(0xFFA49EB1),
        separator = Color(0xFFC5C0D1),
        paper = Color(0xFFFBF9FF),
        card = Color(0xFFFCFBFF),
        low = Color(0xFFF4F1F9),
        grouped = Color(0xFFF1EFF7),
        high = Color(0xFFEFEDF6),
        bars = Color(0xFFEBE8F3),
        track = Color(0xFFDCD8E5),
        fill = Color(0xFFD9D5E2),
        section = Color(0xFFE4E1EA),
        error = Color(0xFFB02125),
    )

private val PurpleNight =
    ThemeShades(
        accent = Color(0xFFCDB6F9),
        onAccent = Color(0xFF272035),
        accentContainer = Color(0xFF403751),
        onAccentContainer = Color(0xFFE3D7FB),
        secondary = Color(0xFFA29AB2),
        selection = Color(0xFF403653),
        onSelection = Color(0xFFE4E1E9),
        tertiary = Color(0xFFF2ADCD),
        tertiaryContainer = Color(0xFF4F3340),
        onTertiaryContainer = Color(0xFFFACADF),
        text = Color(0xFFDCDAE1),
        secondaryText = Color(0xFFA8A4AF),
        tertiaryText = Color(0xFF65626B),
        accessory = Color(0xFF64626A),
        separator = Color(0xFF48464D),
        paper = Color(0xFF1A191D),
        card = Color(0xFF26242A),
        low = Color(0xFF252329),
        grouped = Color(0xFF1A191D),
        high = Color(0xFF26242A),
        bars = Color(0xFF29272D),
        track = Color(0xFF3C3941),
        fill = Color(0xFF3B3840),
        section = Color(0xFF2B2930),
        error = Color(0xFFFF7376),
    )

private val PinkDay =
    ThemeShades(
        accent = Color(0xFF9A3F5D),
        onAccent = Color(0xFFFFFBFC),
        accentContainer = Color(0xFFFFDBE3),
        onAccentContainer = Color(0xFF7E2546),
        secondary = Color(0xFF825662),
        selection = Color(0xFFF2CBD5),
        onSelection = Color(0xFF43242D),
        tertiary = Color(0xFF9E5D36),
        tertiaryContainer = Color(0xFFFEDDCC),
        onTertiaryContainer = Color(0xFF6A3A1D),
        text = Color(0xFF3A282D),
        secondaryText = Color(0xFF71545D),
        tertiaryText = Color(0xFFB7A0A6),
        accessory = Color(0xFFB29BA1),
        separator = Color(0xFFD2BEC3),
        paper = Color(0xFFFFF8FA),
        card = Color(0xFFFEFBFC),
        low = Color(0xFFF9F0F2),
        grouped = Color(0xFFF7EEF0),
        high = Color(0xFFF6ECEE),
        bars = Color(0xFFF4E6EA),
        track = Color(0xFFE6D6DA),
        fill = Color(0xFFE3D3D7),
        section = Color(0xFFEAE0E3),
        error = Color(0xFFB02125),
    )

private val PinkNight =
    ThemeShades(
        accent = Color(0xFFF7ACC0),
        onAccent = Color(0xFF351C23),
        accentContainer = Color(0xFF51333B),
        onAccentContainer = Color(0xFFFDD2DC),
        secondary = Color(0xFFB3979D),
        selection = Color(0xFF53323B),
        onSelection = Color(0xFFE9E0E2),
        tertiary = Color(0xFFF3B38F),
        tertiaryContainer = Color(0xFF503527),
        onTertiaryContainer = Color(0xFFFBCEB6),
        text = Color(0xFFE2D9DB),
        secondaryText = Color(0xFFB0A3A6),
        tertiaryText = Color(0xFF6B6063),
        accessory = Color(0xFF6A6163),
        separator = Color(0xFF4D4447),
        paper = Color(0xFF1D1819),
        card = Color(0xFF2A2425),
        low = Color(0xFF292324),
        grouped = Color(0xFF1D1819),
        high = Color(0xFF2A2425),
        bars = Color(0xFF2D2628),
        track = Color(0xFF42383A),
        fill = Color(0xFF413739),
        section = Color(0xFF30282A),
        error = Color(0xFFFF7376),
    )

// The greys of the red theme lean to ivory, as the fields of its frames do: a rosy page would read as the ayah of a red
// bookmark, and as the pink theme. Its accent is a wine red and its error an orange red, so that «حذف» does not look like
// any other button.
private val RedDay =
    ThemeShades(
        accent = Color(0xFF932F33),
        onAccent = Color(0xFFFFFBFA),
        accentContainer = Color(0xFFFFDCDA),
        onAccentContainer = Color(0xFF852128),
        secondary = Color(0xFF845755),
        selection = Color(0xFFF4CCCA),
        onSelection = Color(0xFF452423),
        tertiary = Color(0xFF90651F),
        tertiaryContainer = Color(0xFFF9E0C0),
        onTertiaryContainer = Color(0xFF604008),
        text = Color(0xFF3B2921),
        secondaryText = Color(0xFF725649),
        tertiaryText = Color(0xFFB8A197),
        accessory = Color(0xFFB39C92),
        separator = Color(0xFFD2BFB6),
        paper = Color(0xFFFFF9F6),
        card = Color(0xFFFFFBFA),
        low = Color(0xFFFAF1ED),
        grouped = Color(0xFFF7EEEA),
        high = Color(0xFFF6ECE8),
        bars = Color(0xFFF4E7E1),
        track = Color(0xFFE7D6CF),
        fill = Color(0xFFE4D3CC),
        section = Color(0xFFE7E2DA),
        error = Color(0xFFB93A12),
    )

private val RedNight =
    ThemeShades(
        accent = Color(0xFFFE9B98),
        onAccent = Color(0xFF361D1C),
        accentContainer = Color(0xFF523332),
        onAccentContainer = Color(0xFFFFD2D0),
        secondary = Color(0xFFB49795),
        selection = Color(0xFF543231),
        onSelection = Color(0xFFE9E1DD),
        tertiary = Color(0xFFE4BA7F),
        tertiaryContainer = Color(0xFF4A3820),
        onTertiaryContainer = Color(0xFFF0D3AC),
        text = Color(0xFFE2DAD6),
        secondaryText = Color(0xFFB0A39D),
        tertiaryText = Color(0xFF6C615C),
        accessory = Color(0xFF6B615D),
        separator = Color(0xFF4E4541),
        paper = Color(0xFF1D1816),
        card = Color(0xFF2A2421),
        low = Color(0xFF292320),
        grouped = Color(0xFF1D1816),
        high = Color(0xFF2A2421),
        bars = Color(0xFF2D2623),
        track = Color(0xFF423834),
        fill = Color(0xFF413733),
        section = Color(0xFF302825),
        error = Color(0xFFFF8A65),
    )

// Black and gold, as the covering of the Kaaba has them. Black cannot be the accent: it is the colour of the text. So the
// accent is gold at both times, by day dark enough to read as bronze on the app's own cream page. What marks an ayah is a
// warm grey: in gold it would read as a favorite or as the ayah of a yellow bookmark. The second line is a little darker
// by day and lighter by night than in the others, to be read on that grey. The tertiary is the green of aged copper.
private val OnyxDay =
    ThemeShades(
        accent = Color(0xFF75560F),
        onAccent = Color(0xFFFFFCF7),
        accentContainer = Color(0xFFF7E1BA),
        onAccentContainer = Color(0xFF583D0D),
        secondary = Color(0xFF6D6151),
        selection = Color(0xFFD6CFC7),
        onSelection = Color(0xFF312B25),
        tertiary = Color(0xFF2B7572),
        tertiaryContainer = Color(0xFFC8EAE7),
        onTertiaryContainer = Color(0xFF104F4C),
        text = Color(0xFF312B25),
        secondaryText = Color(0xFF5F564B),
        tertiaryText = Color(0xFFAFA498),
        accessory = Color(0xFFBAA48A),
        separator = Color(0xFFD1C0AC),
        paper = Color(0xFFFFF9F2),
        card = Color(0xFFFFFBF7),
        low = Color(0xFFF7F0E6),
        grouped = Color(0xFFF5EFE9),
        high = Color(0xFFF5EDE4),
        bars = Color(0xFFF2E9DD),
        track = Color(0xFFE4D8CA),
        fill = Color(0xFFE0D5C8),
        section = Color(0xFFF0E4D6),
        error = Color(0xFFB02125),
    )

private val OnyxNight =
    ThemeShades(
        accent = Color(0xFFE3C27E),
        onAccent = Color(0xFF2B2216),
        accentContainer = Color(0xFF473925),
        onAccentContainer = Color(0xFFF1DAAF),
        secondary = Color(0xFFAB9C85),
        selection = Color(0xFF433F3B),
        onSelection = Color(0xFFE6E2DD),
        tertiary = Color(0xFF92CCC7),
        tertiaryContainer = Color(0xFF25403E),
        onTertiaryContainer = Color(0xFFB9DFDB),
        text = Color(0xFFDFDBD7),
        secondaryText = Color(0xFFB0AAA3),
        tertiaryText = Color(0xFF68625C),
        accessory = Color(0xFF67635D),
        separator = Color(0xFF4A4641),
        paper = Color(0xFF1A1816),
        card = Color(0xFF272522),
        low = Color(0xFF262421),
        grouped = Color(0xFF1A1816),
        high = Color(0xFF272522),
        bars = Color(0xFF2A2724),
        track = Color(0xFF3D3A35),
        fill = Color(0xFF3D3934),
        section = Color(0xFF2D2A26),
        error = Color(0xFFFF7376),
    )

// The turquoise of glazed tiles. The green theme has a teal accent by night too; this one is paler, and its page and its
// surfaces go with it. The tertiary is the coral of its flowers.
private val TurquoiseDay =
    ThemeShades(
        accent = Color(0xFF006A66),
        onAccent = Color(0xFFF9FDFC),
        accentContainer = Color(0xFFC0EDE8),
        onAccentContainer = Color(0xFF134F4A),
        secondary = Color(0xFF456965),
        selection = Color(0xFFB3DED9),
        onSelection = Color(0xFF17322F),
        tertiary = Color(0xFF9C5D40),
        tertiaryContainer = Color(0xFFFDDECC),
        onTertiaryContainer = Color(0xFF6D3820),
        text = Color(0xFF1E302E),
        secondaryText = Color(0xFF48615E),
        tertiaryText = Color(0xFF94ABA8),
        accessory = Color(0xFF8EA5A2),
        separator = Color(0xFFB2C7C4),
        paper = Color(0xFFF4FBFA),
        card = Color(0xFFF8FDFC),
        low = Color(0xFFEBF4F3),
        grouped = Color(0xFFE9F2F1),
        high = Color(0xFFE5F0EF),
        bars = Color(0xFFDFEDEB),
        track = Color(0xFFCBDDDB),
        fill = Color(0xFFC8DAD8),
        section = Color(0xFFD9E5E3),
        error = Color(0xFFB02125),
    )

private val TurquoiseNight =
    ThemeShades(
        accent = Color(0xFF81D0C8),
        onAccent = Color(0xFF0D2826),
        accentContainer = Color(0xFF1F413E),
        onAccentContainer = Color(0xFFB5E6E1),
        secondary = Color(0xFF88A4A0),
        selection = Color(0xFF1A423E),
        onSelection = Color(0xFFDBE4E3),
        tertiary = Color(0xFFF6B190),
        tertiaryContainer = Color(0xFF513429),
        onTertiaryContainer = Color(0xFFF8CFB8),
        text = Color(0xFFD5DDDC),
        secondaryText = Color(0xFF9BA9A7),
        tertiaryText = Color(0xFF5A6564),
        accessory = Color(0xFF5C6564),
        separator = Color(0xFF3F4847),
        paper = Color(0xFF141A19),
        card = Color(0xFF202726),
        low = Color(0xFF1F2625),
        grouped = Color(0xFF141A19),
        high = Color(0xFF202726),
        bars = Color(0xFF222928),
        track = Color(0xFF323C3B),
        fill = Color(0xFF313C3A),
        section = Color(0xFF232C2B),
        error = Color(0xFFFF7376),
    )

/** «السمة الأصلية» */
private val ClassicOrnamentColors =
    onEachBackground(AppColors(LightAyahColors, LightColors), AppColors(DarkAyahColors, DarkColors))

/** «السمة الخضراء» */
private val GreenOrnamentColors =
    framed(
        OrnamentStyle.GREEN,
        day = FrameInks(header = Color(0xFF567A66), marker = Color(0xFF24312A), footer = Color(0xFF3F5C4B)),
        night =
            FrameInks(
                header = Color(0xFF7F9A8A),
                marker = DarkAyahColors.quranMarkerText,
                footer = Color(0xFF9DB3A5),
            ),
    )

/** «السمة الزرقاء» */
private val BlueOrnamentColors =
    coloured(
        OrnamentStyle.BLUE,
        day = FrameInks(header = Color(0xFF3A6E85), marker = Color(0xFF12303E), footer = Color(0xFF2B5A70)),
        night =
            FrameInks(
                header = Color(0xFF7E9BA8),
                marker = DarkAyahColors.quranMarkerText,
                footer = Color(0xFFA3BAC6),
            ),
        dayShades = BlueDay,
        nightShades = BlueNight,
        white = BlueWhite,
        black = BlueBlack,
    )

/** «السمة الزرقاء الذهبية» */
private val LapisOrnamentColors =
    coloured(
        OrnamentStyle.LAPIS,
        day = FrameInks(header = Color(0xFF835F26), marker = Color(0xFF14213F), footer = Color(0xFF374C7F)),
        night =
            FrameInks(
                header = Color(0xFFAB926C),
                marker = DarkAyahColors.quranMarkerText,
                footer = Color(0xFFCDB283),
            ),
        dayShades = LapisDay,
        nightShades = LapisNight,
        white = LapisWhite,
        black = LapisBlack,
    )

/** «السمة البنفسجية» */
private val PurpleOrnamentColors =
    coloured(
        OrnamentStyle.PURPLE,
        day = FrameInks(header = Color(0xFF6D578A), marker = Color(0xFF312441), footer = Color(0xFF584573)),
        night =
            FrameInks(
                header = Color(0xFF9D92AF),
                marker = DarkAyahColors.quranMarkerText,
                footer = Color(0xFFBAB1C7),
            ),
        dayShades = PurpleDay,
        nightShades = PurpleNight,
        white = PurpleWhite,
        black = PurpleBlack,
    )

/** «السمة الزهرية» */
private val PinkOrnamentColors =
    coloured(
        OrnamentStyle.PINK,
        day = FrameInks(header = Color(0xFF894E65), marker = Color(0xFF401F2C), footer = Color(0xFF723B51)),
        night =
            FrameInks(
                header = Color(0xFFAE8E9A),
                marker = DarkAyahColors.quranMarkerText,
                footer = Color(0xFFC7AEB7),
            ),
        dayShades = PinkDay,
        nightShades = PinkNight,
        white = PinkWhite,
        black = PinkBlack,
    )

/** «السمة الحمراء» */
private val RedOrnamentColors =
    coloured(
        OrnamentStyle.RED,
        day = FrameInks(header = Color(0xFF944A48), marker = Color(0xFF42201F), footer = Color(0xFF7C3836)),
        night =
            FrameInks(
                header = Color(0xFFB58D8A),
                marker = DarkAyahColors.quranMarkerText,
                footer = Color(0xFFCDADAB),
            ),
        dayShades = RedDay,
        nightShades = RedNight,
        white = RedWhite,
        black = RedBlack,
    )

/** «السمة السوداء الذهبية» */
private val OnyxOrnamentColors =
    coloured(
        OrnamentStyle.ONYX,
        day = FrameInks(header = Color(0xFF7D6030), marker = Color(0xFF1C1814), footer = Color(0xFF4F4536)),
        night =
            FrameInks(
                header = Color(0xFFAD946A),
                marker = DarkAyahColors.quranMarkerText,
                footer = Color(0xFFCBB283),
            ),
        dayShades = OnyxDay,
        nightShades = OnyxNight,
        white = OnyxWhite,
        black = OnyxBlack,
    )

/** «السمة الفيروزية» */
private val TurquoiseOrnamentColors =
    coloured(
        OrnamentStyle.TURQUOISE,
        day = FrameInks(header = Color(0xFF2F726D), marker = Color(0xFF0F3432), footer = Color(0xFF255A56)),
        night =
            FrameInks(
                header = Color(0xFF7D9E9A),
                marker = DarkAyahColors.quranMarkerText,
                footer = Color(0xFFA3BDB9),
            ),
        dayShades = TurquoiseDay,
        nightShades = TurquoiseNight,
        white = TurquoiseWhite,
        black = TurquoiseBlack,
    )

/** The app in its own cream and charcoal, with the frames of [style] and their inks on the page. */
private fun framed(
    style: OrnamentStyle,
    day: FrameInks,
    night: FrameInks,
): OrnamentColors =
    onEachBackground(
        AppColors(LightAyahColors.beside(style, day), LightColors),
        AppColors(DarkAyahColors.beside(style, night), DarkColors),
    )

/** The whole app in the colours of [style]. */
private fun coloured(
    style: OrnamentStyle,
    day: FrameInks,
    night: FrameInks,
    dayShades: ThemeShades,
    nightShades: ThemeShades,
    white: Surfaces,
    black: BlackShades,
): OrnamentColors {
    val light =
        AppColors(
            LightAyahColors.wearing(dayShades).beside(style, day),
            LightColors.wearing(dayShades, inverse = nightShades).withFixed(dayShades, nightShades),
        )
    val dark =
        AppColors(
            DarkAyahColors.wearing(nightShades).beside(style, night),
            DarkColors.wearing(nightShades, inverse = dayShades).withFixed(dayShades, nightShades),
        )
    return onEachBackground(light, dark, cream = light.on(CreamSurfaces), white, black)
}

private fun onEachBackground(
    light: AppColors,
    dark: AppColors,
    cream: AppColors = light,
    white: Surfaces = NeutralWhite,
    black: BlackShades = NeutralBlack,
) = OrnamentColors(
    light = light,
    white = light.on(white),
    cream = cream,
    dark = dark,
    black = dark.on(black.over(dark.tokens)),
)

private fun AyahColors.beside(
    style: OrnamentStyle,
    inks: FrameInks,
): AyahColors =
    copy(
        quranHeaderText = inks.header,
        quranMarkerText = inks.marker,
        quranFooterText = inks.footer,
        ornaments = style,
    )

private fun AyahColors.wearing(shades: ThemeShades): AyahColors =
    copy(
        tint = shades.accent,
        tintHighlight = shades.accentContainer,
        text = shades.text,
        textLegacy = shades.text,
        secondaryText = shades.secondaryText,
        tertiaryText = shades.tertiaryText,
        redText = shades.error,
        groupedBackground = shades.grouped,
        secondaryGroupedBackground = shades.card,
        dialogBackground = shades.grouped,
        groupedAccessory = shades.accessory,
        tertiaryBackground = shades.fill,
        selection = shades.fill,
        separator = shades.separator,
        sliderTrack = shades.track,
        controlFill = if (isDark) shades.fill else shades.bars,
        pillBorder = if (isDark) pillBorder else shades.separator,
        quranBackground = shades.paper,
        quranBars = shades.bars,
        quranSecondaryBackground = shades.high,
        quranTint = shades.secondary,
        quranSection = shades.section,
        quranSelection = shades.selection,
        tafsirReference = shades.accent,
    )

/** [inverse] is the same theme at the other time of day, whose accent stands on the inverse surface. */
private fun ColorScheme.wearing(
    shades: ThemeShades,
    inverse: ThemeShades,
): ColorScheme =
    copy(
        primary = shades.accent,
        onPrimary = shades.onAccent,
        primaryContainer = shades.accentContainer,
        onPrimaryContainer = shades.onAccentContainer,
        inversePrimary = inverse.accent,
        secondary = shades.secondary,
        secondaryContainer = shades.selection,
        onSecondaryContainer = shades.onSelection,
        tertiary = shades.tertiary,
        tertiaryContainer = shades.tertiaryContainer,
        onTertiaryContainer = shades.onTertiaryContainer,
        background = shades.paper,
        onBackground = shades.text,
        surface = shades.paper,
        onSurface = shades.text,
        surfaceVariant = shades.fill,
        onSurfaceVariant = shades.secondaryText,
        inverseSurface = shades.text,
        inverseOnSurface = shades.low,
        error = shades.error,
        onErrorContainer = shades.error,
        outline = shades.accessory,
        outlineVariant = shades.separator,
        surfaceBright = shades.paper,
        surfaceDim = shades.track,
        surfaceContainerLowest = shades.card,
        surfaceContainerLow = shades.low,
        surfaceContainer = shades.grouped,
        surfaceContainerHigh = shades.high,
        surfaceContainerHighest = shades.bars,
    )

/** Material's fixed roles, which are the same by day and by night: pale containers and the text on them. */
private fun ColorScheme.withFixed(
    day: ThemeShades,
    night: ThemeShades,
): ColorScheme =
    copy(
        primaryFixed = day.accentContainer,
        primaryFixedDim = night.accent,
        onPrimaryFixed = night.onAccent,
        onPrimaryFixedVariant = day.onAccentContainer,
        secondaryFixed = day.selection,
        secondaryFixedDim = night.secondary,
        onSecondaryFixed = day.onSelection,
        onSecondaryFixedVariant = day.onSelection,
        tertiaryFixed = day.tertiaryContainer,
        tertiaryFixedDim = night.tertiary,
        onTertiaryFixed = day.onTertiaryContainer,
        onTertiaryFixedVariant = day.onTertiaryContainer,
    )
