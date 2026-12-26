package com.haithamassoli.aywabayan.ui.pack

/** Hand-made palette PNGs in hex, for each platform's [decodeLineMask] to read. */
internal object PalettePngs {
    const val WIDTH = 4
    const val ODD_WIDTH = 3

    /** The alphas of the 4×2 pixels, row by row. */
    val ALPHAS = listOf(0, 255, 128, 37, 1, 200, 64, 254)

    /**
     * A 4×2 palette PNG of 8 bits a pixel, the format of the pack's lines: pixel i has the alpha of entry i. The
     * entries differ in colour too (black, red, green, white, brown), so that only the alpha may survive the decode.
     */
    const val LINE =
        "89504e470d0a1a0a0000000d494844520000000400000002080300000048768d5100000018504c5445000000000000" +
            "c81e1e000000147828000000ffffff8c7f50096317900000000874524e5300ff802501c840febf3c9cbe00000012" +
            "4944415478da6360606462666061656307000064001d3478b1770000000049454e44ae426082"
    const val LINE_IN_TWO_CHUNKS =
        "89504e470d0a1a0a0000000d494844520000000400000002080300000048768d5100000018504c5445000000000000" +
            "c81e1e000000147828000000ffffff8c7f50096317900000000874524e5300ff802501c840febf3c9cbe00000009" +
            "4944415478da63606064626660d70c4646000000094944415461656307000064001df9a0e38e0000000049454e44" +
            "ae426082"

    /** The same pixels, the first row stored as differences to the pixel before (PNG's «Sub» filter). */
    const val FILTERED =
        "89504e470d0a1a0a0000000d494844520000000400000002080300000048768d5100000018504c5445000000000000" +
            "c81e1e000000147828000000ffffff8c7f50096317900000000874524e5300ff802501c840febf3c9cbe00000012" +
            "4944415478da636460646464606165630700005b001bcf01cfad0000000049454e44ae426082"

    /** The same pixels at 4 bits, and their first six in rows of three. */
    const val FOUR_BITS =
        "89504e470d0a1a0a0000000d49484452000000040000000204030000008d86605000000018504c5445000000000000" +
            "00000000000000000000000000000000000056371c2a0000000874524e5300ff802501c840febf3c9cbe0000000e" +
            "4944415478da63605466704d0700018800d167f856a00000000049454e44ae426082"
    const val FOUR_BITS_ODD =
        "89504e470d0a1a0a0000000d49484452000000030000000204030000006f5a7b2900000018504c5445000000000000" +
            "00000000000000000000000000000000000056371c2a0000000874524e5300ff802501c840febf3c9cbe0000000e" +
            "4944415478da6360546030090000014300a6c3a5112b0000000049454e44ae426082"

    /** Images that are not of the pack's kind or are damaged, made from [LINE] and named for the failure message. */
    fun notOfThePack(): Map<String, ByteArray> {
        val line = LINE.hexToByteArray()

        fun changed(
            at: Int,
            value: Byte,
        ) = line.copyOf().also { it[at] = value }
        return mapOf(
            "rows with a filter" to FILTERED.hexToByteArray(),
            "2 bits a pixel" to changed(at = 24, value = 2),
            "fewer pixels than its size" to changed(at = 24, value = 4),
            "colours without a palette" to changed(at = 25, value = 6),
            "interlaced" to changed(at = 28, value = 1),
            "wider than its pixels" to changed(at = 19, value = 5),
            "a bad pixel stream" to changed(at = line.size - 24, value = 0),
            "cut short" to line.copyOf(line.size - 20),
            "not an image" to byteArrayOf(1, 2, 3, 4),
        )
    }
}
