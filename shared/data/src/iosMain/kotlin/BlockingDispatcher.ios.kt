package com.haithamassoli.aywabayan.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Threads of the system's pool (Grand Central Dispatch), which `Dispatchers.Default` runs on: it starts another one
 * when a thread blocks, and ends those with nothing to do.
 *
 * `Dispatchers.IO` of kotlinx.coroutines (seen in 1.11.0 and 1.12.0-rc01) has workers of its own on Kotlin/Native. Each
 * one waits for work inside a `runBlocking`, whose keep-alive sets a timer of 100 ms again and again, and none is ever
 * ended: the busiest moment of a start leaves dozens of them.
 *
 * The bound keeps blocked threads from using up the pool, which stops at 64 and also carries what computes on
 * `Dispatchers.Default`: without it, enough waiting calls would hold up the decoding of a page.
 */
actual val blockingDispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(BLOCKING_CALLS, "blocking")

/** Calls that may block at once; the others wait. On an iPhone 11, 8, 16 and 32 read files and databases equally fast. */
internal const val BLOCKING_CALLS = 16
