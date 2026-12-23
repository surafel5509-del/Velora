package com.velora.core.common

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Coroutine dispatchers, injected via Hilt so use cases and repositories
 * stay testable (tests substitute test dispatchers).
 */
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val main: CoroutineDispatcher
    val default: CoroutineDispatcher
}
