package com.haithamassoli.aywabayan.ui.settings

import com.haithamassoli.aywabayan.ui.backup.AfterRestore
import com.haithamassoli.aywabayan.ui.navigation.Route

/** Where Settings leads: back, to the other screens, and out of all of them once a backup was imported. */
internal class SettingsDoors(
    val back: () -> Unit,
    val open: (Route) -> Unit,
    val restore: (AfterRestore) -> Unit,
)
