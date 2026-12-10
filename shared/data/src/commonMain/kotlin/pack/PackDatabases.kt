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
     * A second connection to quran-core.db, for the search alone. The search reads the whole text of the mushaf
     * (6,236 ayahs, about a million characters) when it first opens; on [core] the reader's page loads and the
     * tafsir's ayah texts would queue behind that read.
     */
    val coreSearch = ReadOnlyDatabase { pack.databasePath(PackDatabase.CORE) }
    val study = ReadOnlyDatabase { pack.databasePath(PackDatabase.STUDY) }
}
