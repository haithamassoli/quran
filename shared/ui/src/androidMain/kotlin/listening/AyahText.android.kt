package com.haithamassoli.aywabayan.ui.listening

import android.os.Build

// From Android 11 on, AOSP's SkiaCanvas records the shadow of a text as a drawing of its own, ahead of the letters.
internal actual val layerFadesShadows: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
