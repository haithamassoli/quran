package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Threads of the system's pool (Grand Central Dispatch), which `Dispatchers.Default` runs on: it ends those with
 * nothing to do. The pages are decoded there too, so reading them there gives them nothing new to wait for.
 *
 * `Dispatchers.IO` of kotlinx.coroutines (seen in 1.11.0 and 1.12.0-rc01) has workers of its own on Kotlin/Native. Each
 * one waits for work inside a `runBlocking`, whose keep-alive sets a timer of 100 ms again and again, and none is ever
 * ended.
 *
 * The bound keeps blocked threads from using up the pool, which stops at 64: without it, enough waiting reads would
 * hold up everything that computes.
 */
internal actual val packDispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(READS_AT_ONCE, "pack")

/** On an iPhone 11, 8, 16 and 32 read files and databases equally fast. */
private const val READS_AT_ONCE = 16
