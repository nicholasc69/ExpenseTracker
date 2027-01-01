package com.spentflow.tracker.utils

import kotlinx.coroutines.CancellationException

/**
 * Executes [block] and wraps its outcome in a [Result], rethrowing [CancellationException]
 * so coroutine structured concurrency cancellation is never silently swallowed.
 *
 * @param block Operation to run.
 * @return [Result.success] with the value returned by [block], or [Result.failure] for non-cancellation [Exception]s.
 */
inline fun <T> runSuspendCatching(block: () -> T): Result<T> {
    return try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }
}
