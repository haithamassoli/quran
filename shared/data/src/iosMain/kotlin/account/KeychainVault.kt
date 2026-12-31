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
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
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
                val status = onEntry(kSecReturnData to kCFBooleanTrue) { SecItemCopyMatching(it, found.ptr) }
                val data = if (status == errSecSuccess) CFBridgingRelease(found.value) as? NSData else null
                data?.let { NSString.create(it, NSUTF8StringEncoding)?.toString() }
            }
        }

    override suspend fun write(secret: String?) =
        withContext(Dispatchers.IO) {
            val removed = onEntry { SecItemDelete(it) }
            check(removed == errSecSuccess || removed == errSecItemNotFound) { "The Keychain refused: $removed" }
            if (secret == null) return@withContext
            val data = CFBridgingRetain(NSString.create(string = secret).dataUsingEncoding(NSUTF8StringEncoding))
            val added =
                onEntry(
                    kSecValueData to data,
                    kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
                ) { SecItemAdd(it, null) }
            CFRelease(data)
            check(added == errSecSuccess) { "The Keychain refused: $added" }
        }

    /**
     * Runs [block] with the entry and what is [asked] of it. A Kotlin map would do for all but the `true` of
     * [kSecReturnData]: it crosses over as a number of Kotlin's own, which the Keychain refuses (-50).
     */
    private fun onEntry(
        vararg asked: Pair<CFTypeRef?, CFTypeRef?>,
        block: (CFDictionaryRef?) -> OSStatus,
    ): OSStatus {
        val service = CFBridgingRetain("account")
        val query =
            CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(query, kSecAttrService, service)
        for ((key, value) in asked) CFDictionaryAddValue(query, key, value)
        return block(query).also {
            CFRelease(query)
            CFRelease(service)
        }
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
