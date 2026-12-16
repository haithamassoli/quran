package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.graphics.CompositingStrategy

// Skia draws an offscreen layer again on every frame, under the same scale, so it would only add a full-screen
// layer to the preview's frames: the text is drawn scaled in place.
internal actual val TextZoomPreviewCompositing: CompositingStrategy = CompositingStrategy.Auto
