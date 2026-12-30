package com.haithamassoli.aywabayan.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

actual val blockingDispatcher: CoroutineDispatcher = Dispatchers.IO
