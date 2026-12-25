package com.haithamassoli.aywabayan.data.account

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.haithamassoli.aywabayan.data.settings.readPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The secret in [device], which no backup holds, encrypted with a key that never leaves the phone's Keystore. */
internal class KeystoreVault(
    private val device: DataStore<Preferences>,
) : Vault {
    override suspend fun read(): String? =
        withContext(Dispatchers.IO) {
            val stored = device.readPreferences().first()[SECRET] ?: return@withContext null
            try {
                val bytes = Base64.decode(stored, Base64.NO_WRAP)
                val cipher = Cipher.getInstance(CIPHER)
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
                cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
            } catch (
                // The phone lost its key, as some do with an update, or its Keystore fails in a way of its own, checked
                // and unchecked: the reader signs in again.
                @Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception,
            ) {
                null
            }
        }

    override suspend fun write(secret: String?) =
        withContext<Unit>(Dispatchers.IO) {
            val stored =
                secret?.let {
                    val cipher = Cipher.getInstance(CIPHER)
                    cipher.init(Cipher.ENCRYPT_MODE, key())
                    Base64.encodeToString(cipher.iv + cipher.doFinal(it.encodeToByteArray()), Base64.NO_WRAP)
                }
            device.edit { if (stored == null) it.remove(SECRET) else it[SECRET] = stored }
        }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        return KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
            .apply {
                init(
                    KeyGenParameterSpec
                        .Builder(ALIAS, purposes)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build(),
                )
            }.generateKey()
    }

    private companion object {
        val SECRET = stringPreferencesKey("account")
        const val STORE = "AndroidKeyStore"
        const val ALIAS = "account"
        const val CIPHER = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}

/** Android leaves a process its few seconds after the last screen closed, and most often much longer. */
internal actual suspend fun inBackgroundTime(block: suspend () -> Unit) = block()
