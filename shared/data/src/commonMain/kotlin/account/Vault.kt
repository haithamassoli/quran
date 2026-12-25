package com.haithamassoli.aywabayan.data.account

/**
 * The one secret the app keeps, the session of the reader's account, where the system guards it: a key of the Android
 * Keystore encrypts it, on iOS it is in the Keychain. It leaves the device in no backup, so a new phone asks to sign in.
 */
internal interface Vault {
    /** `null` when nothing is kept, or nothing that can still be read. */
    suspend fun read(): String?

    /** `null` forgets it. */
    suspend fun write(secret: String?)
}
