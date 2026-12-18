package com.haithamassoli.aywabayan.ui.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class FeedbackTest {
    @Test
    fun aMailtoLinkCarriesArabicTextAndLineBreaksWhole() {
        // A mail app that reads only the link must get the Arabic whole: UTF-8 bytes, spaces as %20 (a `+` would
        // stay a plus sign in the message), CRLF line breaks, and the separators of the link itself encoded.
        val mail = Mail("a@b.c", "سلام & شكر", "أهلًا\nإصدار 1.2?")
        assertEquals(
            "mailto:a@b.c?subject=%D8%B3%D9%84%D8%A7%D9%85%20%26%20%D8%B4%D9%83%D8%B1" +
                "&body=%D8%A3%D9%87%D9%84%D9%8B%D8%A7%0D%0A%D8%A5%D8%B5%D8%AF%D8%A7%D8%B1%201.2%3F",
            mail.toUri(),
        )
    }
}
