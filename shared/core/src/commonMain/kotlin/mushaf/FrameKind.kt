package com.haithamassoli.aywabayan.core.mushaf

/** The frames of the mushaf page by what they hold: each has its own share of the green and the pink. */
enum class FrameKind {
    /** The frame under a surah's title. */
    SURAH,

    /** The medallion that closes an ayah, with its number or a bookmark's outline. */
    AYAH,

    /** The page number's frame, alone or with the title of a quarter. */
    PAGE,
}
