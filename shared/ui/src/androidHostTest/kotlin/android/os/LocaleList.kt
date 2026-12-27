package android.os

import java.util.Locale

/**
 * The languages of a phone, for the host tests. They find this class before the one of the host's android.jar, a stub
 * without any language, and without one Compose looks up no text and no picture.
 */
internal class LocaleList {
    private val languages = listOf(Locale.forLanguageTag("ar"))

    fun size() = languages.size

    operator fun get(index: Int): Locale = languages[index]

    companion object {
        @JvmStatic
        fun getDefault() = LocaleList()
    }
}
