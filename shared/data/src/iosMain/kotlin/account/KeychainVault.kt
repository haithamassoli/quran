package com.haithamassoli.aywabayan.data.account

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRefVar
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskInvalid
import platform.darwin.OSStatus

/**
 * The Keychain, one entry. Readable once the phone was unlocked after a start, for a sync while it is locked, and never
 * in a backup or on another device.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class KeychainVault : Vault {
    override suspend fun read(): String? =
        withContext(Dispatchers.IO) {
            memScoped {
                val found = alloc<CFTypeRefVar>()
                val query = entry() + (kSecReturnData.key() to true)
                val status = query.asDictionary { SecItemCopyMatching(it, found.ptr) }
                val data = if (status == errSecSuccess) CFBridgingRelease(found.value) as? NSData else null
                data?.let { NSString.create(it, NSUTF8StringEncoding)?.toString() }
            }
        }

    override suspend fun write(secret: String?) =
        withContext(Dispatchers.IO) {
            val removed = entry().asDictionary { SecItemDelete(it) }
            check(removed == errSecSuccess || removed == errSecItemNotFound) { "The Keychain refused: $removed" }
            if (secret == null) return@withContext
            val data = NSString.create(string = secret).dataUsingEncoding(NSUTF8StringEncoding)
            val added =
                (
                    entry() +
                        mapOf(
                            kSecValueData.key() to data,
                            kSecAttrAccessible.key() to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly.key(),
                        )
                ).asDictionary { SecItemAdd(it, null) }
            check(added == errSecSuccess) { "The Keychain refused: $added" }
        }

    private fun entry(): Map<Any?, Any?> =
        mapOf(kSecClass.key() to kSecClassGenericPassword.key(), kSecAttrService.key() to "account")

    /** The constant as an object, still owned by the framework: releasing it here needs one more hold on it first. */
    private fun CFStringRef?.key(): Any? = CFBridgingRelease(CFRetain(this))

    private fun Map<Any?, Any?>.asDictionary(block: (CFDictionaryRef?) -> OSStatus): OSStatus {
        val dictionary = CFBridgingRetain(this)

        @Suppress("UNCHECKED_CAST") // A Kotlin map crosses over as an NSDictionary, which is a CFDictionary.
        return block(dictionary as CFDictionaryRef?).also { dictionary?.let(::CFRelease) }
    }
}

/** iOS stops an app within seconds of leaving it, unless it says that it is finishing something. */
internal actual suspend fun inBackgroundTime(block: suspend () -> Unit) {
    val application = UIApplication.sharedApplication
    var task = UIBackgroundTaskInvalid

    fun end() {
        if (task != UIBackgroundTaskInvalid) application.endBackgroundTask(task)
        task = UIBackgroundTaskInvalid
    }
    task = application.beginBackgroundTaskWithName("sync") { end() }
    try {
        block()
    } finally {
        end()
    }
}
