package com.haithamassoli.aywabayan.data.settings

import kotlinx.serialization.Serializable

/**
 * How the reader shares ayahs, kept for the next share: what was chosen last is usually wanted again. The range is
 * not kept; it starts at the ayah the reader pressed.
 */
@Serializable
data class SharePreferences(
    val format: ShareFormat = ShareFormat.IMAGE,
    /** How the text is spelled and vocalised when shared as text; an image is always in Uthmani script. */
    val script: ShareScript = ShareScript.UTHMANI,
    /** The tafsir added after the ayahs shared as text, as a stable tafsir id (book slug); `null` for none. */
    val tafsir: String? = null,
    val imageTheme: ShareImageTheme = ShareImageTheme.LIGHT,
    /** The image ends with the app's icon and name. */
    val showAppName: Boolean = true,
    /** The link to the ayahs goes with the text or the image. */
    val link: Boolean = true,
)

@Serializable
enum class ShareFormat { IMAGE, TEXT }

@Serializable
enum class ShareScript {
    /** As the mushaf writes it. */
    UTHMANI,

    /** Ordinary spelling, every vowel written. */
    FULL,

    /** Ordinary spelling, the vowels the spelling already gives left out. */
    PARTIAL,

    /** Ordinary spelling with only the shadda. */
    NONE,
}

@Serializable
enum class ShareImageTheme { LIGHT, DARK }
