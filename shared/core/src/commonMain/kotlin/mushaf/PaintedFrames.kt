package com.haithamassoli.aywabayan.core.mushaf

import kotlin.math.roundToInt

/**
 * Repaints a frame of the pack in the colours of another theme («السمة»), in deeper and quieter shades by [night].
 *
 * The painted frames are the pack's own drawings in other colours, so they are painted from them when they are needed
 * instead of being shipped: every pack already released has what they are made of, and all three apps paint them with
 * this one function.
 *
 * [pixels] are the ARGB pixels (not premultiplied) of the **day** frame, [width] to a row, and are painted in place.
 * The day drawings are the source by night too, as they alone give each part a colour of its own. Each part is filled
 * flat and closed by an outline. So a pixel with a part's exact colour takes the part's new one, and a pixel between
 * them, on the soft edge of an outline, keeps its share of the outline and of the part it touches. Telling an edge by
 * its colour alone would not do: halfway between the brown outline and a white vine lies the colour of the buds, and
 * every vine would get a rim of the flowers' colour.
 */
fun paintFrame(
    pixels: IntArray,
    width: Int,
    kind: FrameKind,
    paint: FramePaint,
    night: Boolean,
) {
    require(width > 0 && pixels.size % width == 0) { "Not rows of $width pixels: ${pixels.size}" }
    FramePainter(shadesOf(paint, night), kind, night).paint(pixels, width)
}

/** The parts of the drawings, each with the [day] colour that fills it in the pack and no other part has. */
private enum class FramePart(
    val day: Long,
) {
    VINE(day = 0xFFFFF9F2),

    /** The inner petals of a flower; in the other frames, the field a number is written on. */
    PETAL(day = 0xFFF0E4D6),

    /** The outer petals of a flower, the crown of a medallion, the band around a page number. */
    CROWN(day = 0xFFDFCCB6),
    BUD(day = 0xFFCCB396),
    HEART(day = 0xFFB99A76),
    GROUND(day = 0x4A8A561F),

    /** The ground close around a flower. */
    DEEP_GROUND(day = 0x6B8A561F),
    BORDER(day = 0x218B551F),

    /** The field a surah's title is written on. */
    TITLE_FIELD(day = 0x91E5D5C1),

    /** The field of a bookmarked ayah's medallion: half clear, so that the bookmark's colour shows. */
    BADGE_FIELD(day = 0x80FFF9F3),
}

/** The colours of one theme, by the parts of a surah's frame. */
private class FrameShades(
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

private fun shadesOf(
    paint: FramePaint,
    night: Boolean,
): FrameShades =
    when (paint) {
        FramePaint.GREEN -> if (night) GreenNight else GreenDay
        FramePaint.BLUE -> if (night) BlueNight else BlueDay
    }

private class FramePainter(
    shades: FrameShades,
    kind: FrameKind,
    night: Boolean,
) {
    private val painted = IntArray(FramePart.entries.size) { shades.of(FramePart.entries[it], kind).toInt() }

    // The vines around a page number are holes in its frame. Their outline alone draws them, and a dark one would not
    // show on a dark page.
    private val outline = (if (night && kind == FrameKind.PAGE) shades.vine else shades.outline).toInt()

    fun paint(
        pixels: IntArray,
        width: Int,
    ) {
        val parts = partsOf(pixels)
        for (at in pixels.indices) {
            val part = parts[at].toInt()
            pixels[at] =
                when {
                    part >= 0 -> painted[part]
                    part == CLEAR -> 0
                    pixels[at] == OUTLINE -> outline
                    else -> edge(pixels[at], partBeside(parts, at, width))
                }
        }
    }

    /** Which part fills each pixel, by its place in [FramePart]; [CLEAR] outside the drawing, [EDGE] between parts. */
    private fun partsOf(pixels: IntArray): ByteArray {
        val parts = ByteArray(pixels.size)
        var colour = 0
        var part = CLEAR
        for (at in pixels.indices) {
            // The drawings are flat: most pixels repeat the one before.
            if (pixels[at] != colour) {
                colour = pixels[at]
                part = partFilledWith(colour)
            }
            parts[at] = part.toByte()
        }
        return parts
    }

    private fun partFilledWith(colour: Int): Int =
        when {
            colour ushr ALPHA == 0 -> CLEAR
            else -> DayColours.indices.firstOrNull { isSameColour(colour, DayColours[it]) } ?: EDGE
        }

    /** The nearest part to the edge pixel [at], or [EDGE] when it lies deep in an outline. */
    private fun partBeside(
        parts: ByteArray,
        at: Int,
        width: Int,
    ): Int {
        val x = at % width
        for (step in 0 until Beside.size / 2) {
            val column = x + Beside[2 * step]
            val beside = at + Beside[2 * step] + Beside[2 * step + 1] * width
            if (column in 0 until width && beside in parts.indices && parts[beside] != EDGE.toByte()) {
                return parts[beside].toInt()
            }
        }
        return EDGE
    }

    /** [colour], a mix of the old outline and the old [part], as the same mix of the new ones. */
    private fun edge(
        colour: Int,
        part: Int,
    ): Int {
        if (part == EDGE) return outline
        val old = if (part == CLEAR) 0 else DayColours[part]
        val new = if (part == CLEAR) 0 else painted[part]
        return mix(outline, new, shareOf(colour, from = OUTLINE, to = old))
    }
}

private fun FrameShades.of(
    part: FramePart,
    kind: FrameKind,
): Long =
    when (part) {
        FramePart.VINE -> vine

        FramePart.PETAL -> if (kind == FrameKind.SURAH) petal else field

        // A bright band all around the number would draw the eye to the foot of every page.
        FramePart.CROWN -> if (kind == FrameKind.PAGE) petal else crown

        FramePart.BUD -> bud

        FramePart.HEART -> heart

        FramePart.GROUND -> ground

        FramePart.DEEP_GROUND -> deepGround

        FramePart.BORDER -> border

        FramePart.TITLE_FIELD -> field

        FramePart.BADGE_FIELD -> badgeField
    }

/**
 * Whether two colours are one but for what decoding rounds off: a decoder that premultiplies gives back a half-clear
 * colour a few steps away, the clearer the farther. An opaque colour comes back exact.
 */
private fun isSameColour(
    a: Int,
    b: Int,
): Boolean {
    val alpha = a ushr ALPHA
    if (alpha != b ushr ALPHA) return false
    val rounded = if (alpha == MAX) 0 else MAX / alpha + 1
    return near(a, b, RED, rounded) && near(a, b, GREEN, rounded) && near(a, b, BLUE, rounded)
}

private fun near(
    a: Int,
    b: Int,
    shift: Int,
    distance: Int,
): Boolean = ((a ushr shift) and MAX) - ((b ushr shift) and MAX) in -distance..distance

/** How far [colour] lies on the way [from] one colour [to] another, in `0f..1f`: 0 at [from]. */
private fun shareOf(
    colour: Int,
    from: Int,
    to: Int,
): Float {
    var along = 0f
    var length = 0f
    for (shift in Channels) {
        val start = premultiplied(from, shift)
        val way = premultiplied(to, shift) - start
        along += (premultiplied(colour, shift) - start) * way
        length += way * way
    }
    return if (length == 0f) 0f else (along / length).coerceIn(0f, 1f)
}

/** [share] of the way from the colour [from] to the colour [to]. */
private fun mix(
    from: Int,
    to: Int,
    share: Float,
): Int {
    val alpha = lerp(premultiplied(from, ALPHA), premultiplied(to, ALPHA), share)
    if (alpha.roundToInt() == 0) return 0
    var mixed = 0
    for (shift in Channels) {
        val value = lerp(premultiplied(from, shift), premultiplied(to, shift), share)
        val channel = if (shift == ALPHA) value else value * MAX / alpha
        mixed = mixed or (channel.roundToInt().coerceIn(0, MAX) shl shift)
    }
    return mixed
}

private fun lerp(
    from: Float,
    to: Float,
    share: Float,
): Float = from + (to - from) * share

/** A channel of [colour] times its alpha, the measure in which colours of different alphas mix; the alpha itself. */
private fun premultiplied(
    colour: Int,
    shift: Int,
): Float {
    val alpha = colour ushr ALPHA
    return if (shift == ALPHA) alpha.toFloat() else ((colour ushr shift) and MAX) * alpha / MAX.toFloat()
}

/** What the day drawings are outlined with. */
private const val OUTLINE = 0xFF885822.toInt()

// Of the parts array, beside the places in FramePart.
private const val CLEAR = -1
private const val EDGE = -2

private const val ALPHA = 24
private const val RED = 16
private const val GREEN = 8
private const val BLUE = 0
private const val MAX = 0xFF
private val Channels = intArrayOf(ALPHA, RED, GREEN, BLUE)

private val DayColours = IntArray(FramePart.entries.size) { FramePart.entries[it].day.toInt() }

/** An outline's soft edge is one or two pixels wide. */
private const val EDGE_REACH = 2

/** The steps to the pixels around one, `x` then `y`, the nearest first. */
private val Beside: IntArray =
    (-EDGE_REACH..EDGE_REACH)
        .flatMap { y -> (-EDGE_REACH..EDGE_REACH).map { x -> x to y } }
        .filter { it != 0 to 0 }
        .sortedBy { (x, y) -> x * x + y * y }
        .flatMap { (x, y) -> listOf(x, y) }
        .toIntArray()
