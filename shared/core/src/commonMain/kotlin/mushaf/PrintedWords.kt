package com.haithamassoli.aywabayan.core.mushaf

import com.haithamassoli.aywabayan.core.AyahKey

/*
 * The words of an ayah's Uthmani text, apart by plain spaces, are the printed ones one for one (checked against every
 * ayah of the pack), but for two ayahs: the page of البقرة 1 counts the four words of the basmala printed above «الٓمٓ»,
 * which the text leaves out, and the page of يس 22 cuts «وَمَالِيَ» in two.
 */

/** The number in the ayah's text of this printed word, from 1. Below 1 (the basmala of البقرة 1) it has none. */
val WordRef.textWord: Int
    get() =
        when (ayah) {
            BAQARAH_OPENING -> word - BASMALA_WORDS
            YASIN_SPLIT -> if (word <= 2) 1 else word - 1
            else -> word
        }

/** The printed word where word [textWord] of the ayah's text, from 1, begins: the inverse of [WordRef.textWord]. */
fun AyahKey.printedWord(textWord: Int): WordRef =
    WordRef(
        this,
        when (this) {
            BAQARAH_OPENING -> textWord + BASMALA_WORDS
            YASIN_SPLIT -> if (textWord == 1) 1 else textWord + 1
            else -> textWord
        },
    )

private val BAQARAH_OPENING = AyahKey(2, 1)
private val YASIN_SPLIT = AyahKey(36, 22)
private const val BASMALA_WORDS = 4
