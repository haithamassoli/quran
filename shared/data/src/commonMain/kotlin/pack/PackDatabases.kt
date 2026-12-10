package com.haithamassoli.mathani.data.pack

import com.haithamassoli.mathani.data.sqlite.ReadOnlyDatabase

/**
 * The read-only connections to the pack databases, shared by the repositories. Each one is opened on its first
 * query, after [pack] has reported [DataPackState.Ready], so a query made during the install waits for it.
 */
internal class PackDatabases(
    pack: InstallingDataPack,
) {
    val core = ReadOnlyDatabase { pack.databasePath(PackDatabase.CORE) }
    val study = ReadOnlyDatabase { pack.databasePath(PackDatabase.STUDY) }
}
