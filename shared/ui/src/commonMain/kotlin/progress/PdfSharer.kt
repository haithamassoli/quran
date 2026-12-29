package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Hands a page to the platform's share UI as a PDF: what a teacher prints, and every chat app sends without shrinking
 * it. The page goes in as a picture, since neither system can set Compose's text into a PDF as text.
 */
internal interface PdfSharer {
    /** [page] on one A4 sheet, named [name] (without extension). Suspends while the file is written. */
    suspend fun share(
        page: ImageBitmap,
        name: String,
    )
}

@Composable
internal expect fun rememberPdfSharer(): PdfSharer

/** A4 in points, 72 to the inch, as both systems count a page. */
internal const val A4_WIDTH = 595
internal const val A4_HEIGHT = 842
