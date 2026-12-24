package com.haithamassoli.aywabayan.core.mushaf

/** The colours of one theme, by the parts of a surah's frame. */
internal class FrameShades(
    val outline: Long,
    val vine: Long,
    val petal: Long,
    val crown: Long,
    val bud: Long,
    val heart: Long,
    val ground: Long,
    val deepGround: Long,
    val border: Long,
    val field: Long,
    val badgeField: Long,
)

private val GreenDay =
    FrameShades(
        outline = 0xFF24312A,
        vine = 0xFFFFFCF7,
        petal = 0xFFBCDECB,
        crown = 0xFFF48FC3,
        bud = 0xFFEE3F9F,
        heart = 0xFFD9147F,
        ground = 0xFF40A165,
        deepGround = 0xFF2E8850,
        border = 0xFFE2EFDC,
        field = 0xFFD9E7D0,
        badgeField = 0x80FFFCF7,
    )

private val GreenNight =
    FrameShades(
        outline = 0xFF0E1511,
        vine = 0xFF9DB3A5,
        petal = 0xFF5F8A75,
        crown = 0xFF8F4D6E,
        bud = 0xFFA8437A,
        heart = 0xFFB83C7C,
        ground = 0xFF21543A,
        deepGround = 0xFF17402B,
        border = 0xFF2C3F34,
        field = 0xFF1C2620,
        badgeField = 0x801C2620,
    )

// Quieter than a sky blue, which drew the eye from the text to the frames on the cream page.
private val BlueDay =
    FrameShades(
        outline = 0xFF12303E,
        vine = 0xFFFFFFFF,
        petal = 0xFFD2E3EB,
        crown = 0xFFA4C6D5,
        bud = 0xFF7DACC1,
        heart = 0xFF528FAA,
        ground = 0xFF347FA0,
        deepGround = 0xFF256A8A,
        border = 0xFFCFE1E9,
        field = 0xFFDFECF2,
        badgeField = 0x80FFFFFF,
    )

private val BlueNight =
    FrameShades(
        outline = 0xFF0B151B,
        vine = 0xFFA3BAC6,
        petal = 0xFF6F93A5,
        crown = 0xFF4D7F98,
        bud = 0xFF3F83A3,
        heart = 0xFF2F7EA3,
        ground = 0xFF16506C,
        deepGround = 0xFF0F3C53,
        border = 0xFF233B47,
        field = 0xFF18242B,
        badgeField = 0x8018242B,
    )

// Lapis with gold on ivory, as the illuminated headings of old mushafs have it.
private val LapisDay =
    FrameShades(
        outline = 0xFF14213F,
        vine = 0xFFFFFCF5,
        petal = 0xFFF1E4C6,
        crown = 0xFFE2C27F,
        bud = 0xFFCFA450,
        heart = 0xFFB07E1E,
        ground = 0xFF2B5297,
        deepGround = 0xFF1D3F7C,
        border = 0xFFEBDAB6,
        field = 0xFFF8EDD8,
        badgeField = 0x80FFFCF5,
    )

private val LapisNight =
    FrameShades(
        outline = 0xFF0A0F1C,
        vine = 0xFFC2B79F,
        petal = 0xFFA39270,
        crown = 0xFF9A8050,
        bud = 0xFFA58445,
        heart = 0xFFA07A34,
        ground = 0xFF23427C,
        deepGround = 0xFF172F5C,
        border = 0xFF3A3F50,
        field = 0xFF1A2135,
        badgeField = 0x801A2135,
    )

private val PurpleDay =
    FrameShades(
        outline = 0xFF312441,
        vine = 0xFFFFFFFF,
        petal = 0xFFE4DDF0,
        crown = 0xFFC9BBDF,
        bud = 0xFFB19DCE,
        heart = 0xFF947BB8,
        ground = 0xFF7C5DA3,
        deepGround = 0xFF674A8B,
        border = 0xFFE1DAED,
        field = 0xFFEDE7F5,
        badgeField = 0x80FFFFFF,
    )

private val PurpleNight =
    FrameShades(
        outline = 0xFF14111A,
        vine = 0xFFB8B0C4,
        petal = 0xFF9286A4,
        crown = 0xFF7F6F96,
        bud = 0xFF836FA0,
        heart = 0xFF7F689E,
        ground = 0xFF543E70,
        deepGround = 0xFF3F2E56,
        border = 0xFF3A3246,
        field = 0xFF231F2A,
        badgeField = 0x80241F2A,
    )

// A dusty rose, of which only the flowers are pale: a brighter pink drew the eye from the text.
private val PinkDay =
    FrameShades(
        outline = 0xFF401F2C,
        vine = 0xFFFFFFFF,
        petal = 0xFFF1DAE2,
        crown = 0xFFE0B5C4,
        bud = 0xFFCF94A9,
        heart = 0xFFB8708B,
        ground = 0xFFCB7496,
        deepGround = 0xFFB26181,
        border = 0xFFEFD7DE,
        field = 0xFFF7E5EA,
        badgeField = 0x80FFFFFF,
    )

private val PinkNight =
    FrameShades(
        outline = 0xFF1A0F13,
        vine = 0xFFC4ADB5,
        petal = 0xFFA3818E,
        crown = 0xFF94697A,
        bud = 0xFF9D687D,
        heart = 0xFF9B6078,
        ground = 0xFF723B53,
        deepGround = 0xFF592D40,
        border = 0xFF452F38,
        field = 0xFF291E22,
        badgeField = 0x802A1E22,
    )

// Crimson with gold, as old bindings have it. Its field is ivory and not pale red, which is what marks an ayah with the
// red bookmark; by night the gold also tells it from the pink frames.
private val RedDay =
    FrameShades(
        outline = 0xFF42201F,
        vine = 0xFFFFFBF6,
        petal = 0xFFEDDFC9,
        crown = 0xFFDABE91,
        bud = 0xFFC7A160,
        heart = 0xFFAF8020,
        ground = 0xFF983335,
        deepGround = 0xFF7F2024,
        border = 0xFFEDDBC5,
        field = 0xFFF6E7D4,
        badgeField = 0x80FFFBF6,
    )

private val RedNight =
    FrameShades(
        outline = 0xFF1A0F0F,
        vine = 0xFFC5AFA1,
        petal = 0xFF9C896D,
        crown = 0xFF8C734C,
        bud = 0xFF937544,
        heart = 0xFF906E36,
        ground = 0xFF672324,
        deepGround = 0xFF4C1617,
        border = 0xFF47302A,
        field = 0xFF291F1B,
        badgeField = 0x80291F1B,
    )

internal fun shadesOf(
    paint: FramePaint,
    night: Boolean,
): FrameShades =
    when (paint) {
        FramePaint.GREEN -> if (night) GreenNight else GreenDay
        FramePaint.BLUE -> if (night) BlueNight else BlueDay
        FramePaint.LAPIS -> if (night) LapisNight else LapisDay
        FramePaint.PURPLE -> if (night) PurpleNight else PurpleDay
        FramePaint.PINK -> if (night) PinkNight else PinkDay
        FramePaint.RED -> if (night) RedNight else RedDay
    }
