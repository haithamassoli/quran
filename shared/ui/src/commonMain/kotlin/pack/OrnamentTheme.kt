package com.haithamassoli.aywabayan.ui.pack

import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors

/** Which of the page's four sets of frames: the colours the reader chose, for the light page or the dark one. */
internal data class OrnamentTheme(
    val night: Boolean,
    val style: OrnamentStyle,
)

/** The frames that go with these colours. */
internal val AyahColors.ornamentTheme: OrnamentTheme get() = OrnamentTheme(isDark, ornaments)
