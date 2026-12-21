package com.haithamassoli.aywabayan.data.backup

import com.haithamassoli.aywabayan.core.backup.BackupPlatform

// The JVM target runs the data layer's tests and tools, never a reader's app: it writes as the Android app would.
internal actual val backupPlatform: BackupPlatform = BackupPlatform.ANDROID
