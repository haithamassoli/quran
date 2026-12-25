package com.haithamassoli.aywabayan.data.account

/** The desktop target runs tests only, and signs in nowhere. */
internal class MemoryVault : Vault {
    private var secret: String? = null

    override suspend fun read(): String? = secret

    override suspend fun write(secret: String?) {
        this.secret = secret
    }
}

internal actual suspend fun inBackgroundTime(block: suspend () -> Unit) = block()
