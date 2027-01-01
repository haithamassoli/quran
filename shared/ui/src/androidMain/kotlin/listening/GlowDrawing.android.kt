package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable

private val asItIs = GlowDrawing { _, _, glow -> glow() }

@Composable
internal actual fun rememberGlowDrawing(): GlowDrawing = asItIs
