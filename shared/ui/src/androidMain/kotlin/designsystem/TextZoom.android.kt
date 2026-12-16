package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.graphics.CompositingStrategy

// A hardware layer: the render thread draws the text into it once, at the size it is laid out in, and scales the
// texture on the frames between two steps. Scaled in place, every glyph of a tafsir is rasterised and uploaded
// again at each new size. TextZoomBenchmark.tafsirPinch, emulator, median of 5 traces: render thread 24.6 → 19.4 ms
// a frame, glyph uploads (AtlasTextOp) 1.57 → 0.01 ms. The text mushaf's few large glyphs barely use the atlas;
// its pinch stayed within the emulator's noise (18.8 → 21.1 ms).
internal actual val TextZoomPreviewCompositing: CompositingStrategy = CompositingStrategy.Offscreen
