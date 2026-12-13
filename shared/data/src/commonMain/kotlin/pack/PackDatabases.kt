package com.haithamassoli.aywabayan.data.pack

import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase

/**
 * The read-only connections to the pack databases, shared by the repositories. Each one is opened on its first
 * query, after [pack] has reported [DataPackState.Ready], so a query made during the install waits for it.
 */
internal class PackDatabases(
    pack: InstallingDataPack,
) {
    val core = ReadOnlyDatabase { pack.databasePath(PackDatabase.CORE) }

    /**
     * The first Arabic text query reads all 6,236 ayahs. A separate connection keeps page loads, tafsir
     * and single-ayah lookups on [core] from queuing behind that scan.
     */
    val coreSearch = ReadOnlyDatabase { pack.databasePath(PackDatabase.CORE) }
    val study = ReadOnlyDatabase { pack.databasePath(PackDatabase.STUDY) }
}
